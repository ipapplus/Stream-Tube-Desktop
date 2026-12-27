//! In-app updates from the project's GitHub releases (pre-releases included).
use crate::api::http;
use crate::i18n::tf;
use crate::store;
use crate::ui::{blocking, toast};
use anyhow::{Context as _, Result, anyhow};
use gpui_kit::*;
use semver::Version;
use serde_json::Value;
use std::cmp::Ordering;
use std::sync::atomic::{AtomicBool, Ordering as AtomicOrdering};

const REPO: &str = "ipapplus/Stream-Tube-Desktop";
pub const RELEASES_PAGE: &str = "https://github.com/ipapplus/Stream-Tube-Desktop/releases";

#[derive(Clone, Debug)]
pub struct Release {
    pub tag: String,
    pub name: String,
    pub notes: String,
    pub page: String,
    pub prerelease: bool,
    /// installer (Windows) or archive (Linux) for this platform
    pub asset: Option<Asset>,
}

#[derive(Clone, Debug)]
pub struct Asset {
    pub name: String,
    pub url: String,
    pub size: u64,
    /// SHA-256 that GitHub reports for the file (lowercase hex)
    pub sha256: String,
}

#[derive(Clone, Debug, Default)]
pub enum Status {
    #[default]
    Idle,
    Checking,
    UpToDate,
    Available(Release),
    Downloading(Release, f32),
    Error(String),
}

#[derive(Default)]
pub struct Updates {
    pub status: Status,
}
impl Global for Updates {}

static BUSY: AtomicBool = AtomicBool::new(false);

pub fn current_version() -> &'static str {
    env!("CARGO_PKG_VERSION")
}

fn parse_release_tag(tag: &str) -> Option<Version> {
    Version::parse(tag.strip_prefix('v')?).ok()
}

fn pick_asset(tag: &str, assets: &[Value]) -> Option<Asset> {
    let version = parse_release_tag(tag)?;
    let suffixes: &[&str] = if cfg!(windows) {
        &["setup.exe"]
    } else if cfg!(all(target_os = "linux", target_arch = "x86_64")) {
        &["linux-x86_64.tar.gz", "x86_64.AppImage"]
    } else {
        &[]
    };
    suffixes.iter().find_map(|suffix| {
        let filename = format!("StreamTube-{version}-{suffix}");
        let expected_url = format!("{RELEASES_PAGE}/download/{tag}/{filename}");
        assets.iter().find_map(|asset| {
            if asset.get("name")?.as_str()? != filename {
                return None;
            }
            let url = asset.get("browser_download_url")?.as_str()?;
            // GitHub percent-encodes '+' in tags and asset names.
            if url.replace("%2B", "+").replace("%2b", "+") != expected_url {
                return None;
            }
            let size = asset.get("size")?.as_u64()?;
            let hash = asset.get("digest")?.as_str()?.strip_prefix("sha256:")?;
            if size == 0 || hash.len() != 64 || !hash.bytes().all(|b| b.is_ascii_hexdigit()) {
                return None;
            }
            Some(Asset {
                name: filename.clone(),
                url: url.to_owned(),
                size,
                sha256: hash.to_ascii_lowercase(),
            })
        })
    })
}

/// SHA-256 of a file, as lowercase hex.
pub(crate) fn file_sha256(path: &std::path::Path) -> Result<String> {
    use sha2::{Digest, Sha256};
    use std::io::Read;
    let mut f = std::fs::File::open(path)?;
    let mut h = Sha256::new();
    let mut buf = vec![0u8; 256 * 1024];
    loop {
        let n = f.read(&mut buf)?;
        if n == 0 {
            break;
        }
        h.update(&buf[..n]);
    }
    Ok(h.finalize().iter().map(|b| format!("{b:02x}")).collect())
}

fn verify_download(path: &std::path::Path, size: u64, hash: &str) -> Result<()> {
    if std::fs::metadata(path)?.len() != size {
        anyhow::bail!("the download is incomplete");
    }
    if file_sha256(path)? != hash {
        anyhow::bail!("the download doesn't match the release's checksum");
    }
    Ok(())
}

fn download_asset(
    dir: &std::path::Path,
    asset: &Asset,
    mut progress: impl FnMut(f32),
) -> Result<std::path::PathBuf> {
    std::fs::create_dir_all(dir)?;
    let path = dir.join(&asset.name);
    let partial = path.with_extension("part");
    let result = (|| -> Result<_> {
        let mut file = std::fs::File::create(&partial)?;
        http::download_to(&asset.url, &mut file, |done, _| {
            progress((done as f32 / asset.size as f32).min(1.0));
            done <= asset.size
        })
        .context("download failed")?;
        drop(file);
        verify_download(&partial, asset.size, &asset.sha256)?;
        std::fs::rename(&partial, &path)?;
        Ok(path)
    })();
    if result.is_err() {
        let _ = std::fs::remove_file(&partial);
    }
    result
}

/// The newest published release, if it is newer than this build.
pub fn check() -> Result<Option<Release>> {
    let reply = http::get_json(&format!(
        "https://api.github.com/repos/{REPO}/releases?per_page=15"
    ))?;
    select_release(&reply, current_version())
}

fn select_release(reply: &Value, current: &str) -> Result<Option<Release>> {
    let list = reply
        .as_array()
        .ok_or_else(|| anyhow!("unexpected reply from GitHub"))?;
    let current = Version::parse(current).context("invalid installed version")?;
    let newest = list
        .iter()
        .filter(|r| !r.get("draft").and_then(Value::as_bool).unwrap_or(false))
        .filter_map(|r| {
            let tag = r.get("tag_name")?.as_str()?;
            let version = parse_release_tag(tag)?;
            (version.cmp_precedence(&current) == Ordering::Greater).then_some((tag, r, version))
        })
        .max_by(|a, b| {
            a.2.cmp_precedence(&b.2)
                .then_with(|| a.2.build.is_empty().cmp(&b.2.build.is_empty()))
        });
    let Some((tag, r, _)) = newest else {
        return Ok(None);
    };
    let tag = tag.to_owned();
    let s = |k: &str| r.get(k).and_then(Value::as_str).unwrap_or_default().to_string();
    Ok(Some(Release {
        name: Some(s("name")).filter(|n| !n.is_empty()).unwrap_or_else(|| tag.clone()),
        notes: s("body"),
        page: format!("{RELEASES_PAGE}/tag/{tag}"),
        prerelease: r.get("prerelease").and_then(Value::as_bool).unwrap_or(false),
        asset: r.get("assets").and_then(Value::as_array)
            .and_then(|a| pick_asset(&tag, a)),
        tag,
    }))
}

fn set_status(st: Status, cx: &mut App) {
    cx.default_global::<Updates>().status = st;
    cx.refresh_windows();
}

/// Checks GitHub. `manual` reports "up to date" and errors; the startup check stays
/// quiet unless there is something new (and not skipped).
pub fn check_now(manual: bool, cx: &mut App) {
    if matches!(
        cx.default_global::<Updates>().status,
        Status::Downloading(_, _)
    ) || BUSY.swap(true, AtomicOrdering::SeqCst)
    {
        return;
    }
    set_status(Status::Checking, cx);
    cx.spawn(async move |cx| {
        let res = blocking(check).await;
        BUSY.store(false, AtomicOrdering::SeqCst);
        let _ = cx.update(|cx| match res {
            Ok(Some(rel)) => {
                let skipped = store::kv_get("update_skip").as_deref() == Some(rel.tag.as_str());
                set_status(Status::Available(rel.clone()), cx);
                if manual || !skipped {
                    show_dialog(cx);
                }
            }
            Ok(None) => {
                set_status(Status::UpToDate, cx);
                if manual {
                    toast(cx, tf!("Stream Tube {0} is the latest version", current_version()));
                }
            }
            Err(e) => {
                set_status(if manual { Status::Error(e.to_string()) } else { Status::Idle }, cx);
                if manual {
                    toast(cx, tf!("Could not check for updates: {0}", e));
                }
            }
        });
    })
    .detach();
}

/// Startup check, a few seconds after launch. Also cleans up any previously
/// downloaded installer if `delete_installer_after_update` is enabled.
pub fn check_on_startup(cx: &mut App) {
    let settings = store::settings_snapshot();
    if settings.delete_installer_after_update {
        std::thread::spawn(|| {
            // the installer that just opened this version may still be closing, and
            // Windows doesn't delete a running program
            for _ in 0..12 {
                if delete_installers() {
                    break;
                }
                std::thread::sleep(std::time::Duration::from_secs(5));
            }
        });
    }
    if !settings.check_updates {
        return;
    }
    cx.spawn(async move |cx| {
        cx.background_executor().timer(std::time::Duration::from_secs(6)).await;
        let _ = cx.update(|cx| check_now(false, cx));
    })
    .detach();
}

/// Where updates keep the installers they download: the app's own folder, and the
/// temp folder the first versions used.
fn installer_dirs() -> Vec<std::path::PathBuf> {
    let mut dirs = vec![store::data_dir().join("update")];
    if cfg!(windows) {
        dirs.push(std::env::temp_dir().join("streamtube-update"));
    }
    dirs
}

/// True from the start of a download until it fails: the installer is about to run.
static INSTALLER_IN_USE: parking_lot::Mutex<bool> = parking_lot::Mutex::new(false);

/// Bytes taken by installers left from earlier updates.
pub fn installers_size() -> u64 {
    if *INSTALLER_IN_USE.lock() { 0 } else { size_of_files(&installer_dirs()) }
}

/// Deletes them. False when some could not be deleted yet.
pub fn delete_installers() -> bool {
    let in_use = INSTALLER_IN_USE.lock();
    *in_use || remove_dirs(&installer_dirs())
}

fn size_of_files(dirs: &[std::path::PathBuf]) -> u64 {
    let files = dirs.iter().filter_map(|d| std::fs::read_dir(d).ok()).flatten().flatten();
    files.filter_map(|f| f.metadata().ok()).filter(|m| m.is_file()).map(|m| m.len()).sum()
}

fn remove_dirs(dirs: &[std::path::PathBuf]) -> bool {
    dirs.iter().fold(true, |ok, d| (std::fs::remove_dir_all(d).is_ok() || !d.exists()) && ok)
}

fn show_dialog(cx: &mut App) {
    if let Some(w) = cx.active_window().or_else(|| cx.windows().into_iter().next()) {
        let _ = w.update(cx, |_, window, cx| crate::ui::app::open_dialog(crate::ui::app::Dialog::Update, window, cx));
    }
}

pub fn skip(cx: &mut App) {
    if let Status::Available(r) = &cx.default_global::<Updates>().status {
        store::kv_set("update_skip", &r.tag);
    }
}

/// Downloads the new version and starts installing it. On Windows the installer
/// runs silently, replaces the app and opens it again.
pub fn install(cx: &mut App) {
    let rel = match &cx.default_global::<Updates>().status {
        Status::Available(r) => r.clone(),
        _ => return,
    };
    let Some(asset) = rel.asset.clone().filter(|_| cfg!(windows)) else {
        // no installer for this platform: the release page has the downloads
        let _ = open::that(&rel.page);
        return;
    };
    set_status(Status::Downloading(rel.clone(), 0.0), cx);
    let progress = std::sync::Arc::new(parking_lot::Mutex::new(0.0f32));
    let p2 = progress.clone();
    let result: std::sync::Arc<parking_lot::Mutex<Option<Result<std::path::PathBuf>>>> = Default::default();
    let r2 = result.clone();
    *INSTALLER_IN_USE.lock() = true;
    std::thread::spawn(move || {
        // Keep a staging file in the app's own profile.
        let dir = store::data_dir().join("update");
        let _ = std::fs::remove_dir_all(&dir);
        let res = download_asset(&dir, &asset, |fraction| *p2.lock() = fraction);
        *r2.lock() = Some(res);
    });
    cx.spawn(async move |cx| {
        let res = loop {
            cx.background_executor().timer(std::time::Duration::from_millis(250)).await;
            if let Some(r) = result.lock().take() {
                break r;
            }
            let p = *progress.lock();
            let rel2 = rel.clone();
            cx.update(|cx| set_status(Status::Downloading(rel2, p), cx));
        };
        cx.update(|cx| match res {
            Ok(path) => run_installer(&path, rel, cx),
            Err(e) => {
                *INSTALLER_IN_USE.lock() = false;
                set_status(Status::Available(rel), cx);
                toast(cx, tf!("Update failed: {0}", e));
            }
        });
    })
    .detach();
}

fn installer_command(path: &std::path::Path, executable: Option<&std::path::Path>) -> std::process::Command {
    let mut command = std::process::Command::new(path);
    command.args(["/SP-", "/SILENT", "/SUPPRESSMSGBOXES", "/NORESTART", "/CLOSEAPPLICATIONS", "/RESTARTAPPLICATIONS"]);
    if let Some(dir) = executable.and_then(portable_dir) {
        let mut destination = std::ffi::OsString::from("/DIR=");
        destination.push(dir);
        command.arg("/PORTABLEUPDATE=1").arg(destination);
    }
    command
}

fn portable_dir(executable: &std::path::Path) -> Option<&std::path::Path> {
    let dir = executable.parent()?;
    let name = executable.file_name()?.to_str()?;
    let portable = dir.join("streamtube.portable").is_file() || dir.join("README.md").is_file();
    (name.eq_ignore_ascii_case("streamtube.exe") && portable && dir.join("libmpv-2.dll").is_file()).then_some(dir)
}

fn run_installer(path: &std::path::Path, rel: Release, cx: &mut App) {
    let executable = std::env::current_exe().ok();
    let mut command = installer_command(path, executable.as_deref());
    match command.spawn() {
        Ok(_) => {
            store::kv_set("update_skip", "");
            crate::flush_watch_history(cx);
            cx.quit();
        }
        Err(e) => {
            *INSTALLER_IN_USE.lock() = false;
            set_status(Status::Available(rel), cx);
            toast(cx, tf!("Could not start the installer: {0}", e));
        }
    }
}

#[cfg(test)]
mod tests {
    use super::{installer_command, remove_dirs, select_release, size_of_files};
    #[cfg(any(windows, all(target_os = "linux", target_arch = "x86_64")))]
    use super::pick_asset;
    use serde_json::json;

    fn is_newer(tag: &str, current: &str) -> bool {
        let releases = json!([{"tag_name": tag}]);
        select_release(&releases, current).ok().flatten().is_some()
    }

    #[test]
    fn leftover_installers_are_counted_and_deleted() {
        let base = crate::store::data_dir().join("leftover-installers");
        let dirs = [base.join("update"), base.join("older"), base.join("missing")];
        std::fs::create_dir_all(&dirs[0]).unwrap();
        std::fs::create_dir_all(&dirs[1]).unwrap();
        std::fs::write(dirs[0].join("StreamTube-1.0.0-setup.exe"), [0; 30]).unwrap();
        std::fs::write(dirs[1].join("StreamTube-0.1.0-setup.exe"), [0; 12]).unwrap();
        std::fs::write(base.join("keep.txt"), "x").unwrap();
        assert_eq!(size_of_files(&dirs), 42);
        assert!(remove_dirs(&dirs));
        assert_eq!(size_of_files(&dirs), 0);
        assert!(!dirs[0].exists() && !dirs[1].exists() && base.join("keep.txt").exists());
    }

    #[test]
    fn portable_update_targets_the_running_copy() {
        let dir = crate::store::data_dir().join("Папка Stream Tube");
        std::fs::create_dir_all(&dir).unwrap();
        let executable = dir.join("streamtube.exe");
        let setup = std::path::Path::new("update-setup.exe");
        std::fs::write(dir.join("libmpv-2.dll"), []).unwrap();
        assert!(!installer_command(setup, Some(&executable)).get_args().any(|arg| arg == "/PORTABLEUPDATE=1"));

        // ZIPs released before the marker shipped include the README.
        std::fs::write(dir.join("README.md"), []).unwrap();
        let command = installer_command(setup, Some(&executable));
        let mut destination = std::ffi::OsString::from("/DIR=");
        destination.push(dir);
        assert!(command.get_args().any(|arg| arg == "/PORTABLEUPDATE=1"));
        assert!(command.get_args().any(|arg| arg == destination));
    }
    #[test]
    fn versions() {
        assert!(is_newer("v0.1.0", "0.1.0-alpha"));
        assert!(is_newer("v0.1.0-beta", "0.1.0-alpha"));
        assert!(is_newer("v0.1.0-alpha.2", "0.1.0-alpha"));
        assert!(is_newer("v0.2.0-alpha", "0.1.0"));
        assert!(!is_newer("v0.1.0-alpha", "0.1.0-alpha"));
        assert!(!is_newer("v0.1.0-alpha", "0.1.0"));

        // Full SemVer pre-release ordering, not just the old stage ranking.
        assert!(is_newer("v1.0.0", "1.0.0-rc.2"));
        assert!(is_newer("v1.0.0-rc.2", "1.0.0-beta.11"));
        assert!(is_newer("v1.0.0-beta.11", "1.0.0-beta.2"));
        assert!(is_newer("v1.0.0-beta.2", "1.0.0-beta"));
        assert!(is_newer("v1.0.0-alpha.1", "1.0.0-alpha"));
        assert!(!is_newer("v1.0.0-alpha", "1.0.0-alpha.beta"));

        // Build metadata never affects SemVer precedence.
        assert!(!is_newer("v1.0.3", "1.0.3"));
        assert!(!is_newer("v1.0.3+build.2", "1.0.3+build.1"));
        assert!(is_newer("v1.0.3", "1.0.2+build.2"));
        assert!(is_newer("v1.0.4", "1.0.3+build.1"));
        // Malformed input never produces a phantom update.
        assert!(!is_newer("v1.0.3+", "1.0.3"));
        assert!(!is_newer("v1.0", "1.0.0"));
        assert!(!is_newer("v1.0.3", "not-a-version"));
        assert!(!is_newer("macos-unofficial-0.7.1-alpha", "1.0.3"));
    }

    #[test]
    fn release_selection_prefers_the_exact_public_tag() {
        let releases = json!([
            {"tag_name": "v1.0.3", "name": "Stream Tube 1.0.3"},
            {"tag_name": "v1.0.3+build.1"},
            {"tag_name": "v1.0.4", "draft": true},
            {"tag_name": "macos-unofficial-2.0.0"},
            {"tag_name": "1.0.5"},
            {"tag_name": "v1.0.5+"}
        ]);
        let release = select_release(&releases, "1.0.2+build.3")
            .unwrap()
            .unwrap();
        assert_eq!(release.tag, "v1.0.3");
        assert_eq!(release.name, "Stream Tube 1.0.3");
        assert_eq!(release.page, format!("{}/tag/v1.0.3", super::RELEASES_PAGE));
    }

    /// Build a release fixture with a platform asset and checksum.
    fn fork_release(tag: &str) -> serde_json::Value {
        let version = tag.strip_prefix('v').unwrap();
        let name = if cfg!(windows) {
            format!("StreamTube-{version}-setup.exe")
        } else {
            format!("StreamTube-{version}-linux-x86_64.tar.gz")
        };
        json!({
            "tag_name": tag,
            "name": format!("Stream Tube {version}"),
            "draft": false,
            "prerelease": false,
            "assets": [{
                "name": name,
                "browser_download_url": format!("{}/download/{tag}/{name}", super::RELEASES_PAGE),
                "size": 5,
                "digest": format!("sha256:{}", "ab".repeat(32)),
            }],
        })
    }

    #[test]
    fn equal_versions_with_or_without_build_metadata_never_reinstall() {
        for tag in ["v1.0.3", "v1.0.3+build.1"] {
            for installed in ["1.0.3", "1.0.3+build.2"] {
                assert!(select_release(&json!([fork_release(tag)]), installed).unwrap().is_none());
            }
        }
    }

    #[test]
    fn newer_official_version_is_detected_on_the_fork() {
        let releases = json!([fork_release("v1.0.3"), fork_release("v1.0.4")]);
        let release = select_release(&releases, "1.0.3").unwrap().unwrap();
        assert_eq!(release.tag, "v1.0.4");
        let release = select_release(&releases, "1.0.3+build.1")
            .unwrap()
            .unwrap();
        assert_eq!(release.tag, "v1.0.4");
        // A draft or malformed newer tag is not a release.
        let draft = json!([{"tag_name": "v9.9.9", "draft": true}]);
        assert!(select_release(&draft, "1.0.3").unwrap().is_none());
    }

    #[test]
    fn download_must_match_the_fork_size_and_hash() {
        use std::io::{BufRead, BufReader, Write};
        use std::net::TcpListener;
        use std::time::Duration;

        let dir = crate::store::data_dir().join("checksum-test");
        let name = "setup.exe";
        let path = dir.join(name);
        for (body, valid) in [(b"ab".as_slice(), false), (b"abd", false), (b"abcd", false), (b"abc", true)] {
            let listener = TcpListener::bind(("127.0.0.1", 0)).unwrap();
            let asset = super::Asset {
                url: format!("http://{}/download", listener.local_addr().unwrap()),
                name: name.into(),
                size: 3,
                sha256: "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad".into(),
            };
            let server = std::thread::spawn(move || {
                let (mut connection, _) = listener.accept().unwrap();
                connection.set_read_timeout(Some(Duration::from_secs(5))).unwrap();
                for line in BufReader::new(&connection).lines() {
                    if line.unwrap().is_empty() {
                        break;
                    }
                }
                write!(connection, "HTTP/1.1 200 OK\r\nContent-Length: {}\r\nConnection: close\r\n\r\n", body.len()).unwrap();
                connection.write_all(body).unwrap();
            });
            let downloaded = super::download_asset(&dir, &asset, |_| {});
            assert_eq!(downloaded.is_ok(), valid, "{downloaded:?}");
            server.join().unwrap();
            assert_eq!(path.is_file(), valid);
            assert!(!path.with_extension("part").exists());
        }
        assert_eq!(std::fs::read(&path).unwrap(), b"abc");
        std::fs::remove_file(path).unwrap();
    }

    #[cfg(any(windows, all(target_os = "linux", target_arch = "x86_64")))]
    #[test]
    fn fork_build_metadata_assets_survive_github_percent_encoding() {
        let tag = "v1.0.3+build.1";
        let name = if cfg!(windows) {
            "StreamTube-1.0.3+build.1-setup.exe"
        } else {
            "StreamTube-1.0.3+build.1-linux-x86_64.tar.gz"
        };
        let digest = serde_json::json!(format!("sha256:{}", "AB".repeat(32)));
        let asset = |url: &str| {
            serde_json::json!({
                "name": name,
                "browser_download_url": url,
                "size": 5,
                "digest": digest.clone(),
            })
        };
        let encoded = format!(
            "{}/download/v1.0.3%2Bbuild.1/{}",
            super::RELEASES_PAGE,
            name.replace('+', "%2B")
        );
        let literal = format!("{}/download/{tag}/{name}", super::RELEASES_PAGE);
        let ok = pick_asset(tag, &[asset(&encoded)]).unwrap();
        assert_eq!(ok.name, name);
        assert_eq!(ok.sha256, "ab".repeat(32));
        assert!(pick_asset(tag, &[asset(&literal)]).is_some());

        let wrong = format!(
            "https://github.com/example/foreign-project/releases/download/v1.0.3%2Bbuild.1/{}",
            name.replace('+', "%2B")
        );
        assert!(pick_asset(tag, &[asset(&wrong)]).is_none());
    }

    #[cfg(any(windows, all(target_os = "linux", target_arch = "x86_64")))]
    #[test]
    fn assets_come_from_the_arabic_fork_with_a_checksum() {
        let tag = "v1.0.3";
        let good = if cfg!(windows) {
            "StreamTube-1.0.3-setup.exe"
        } else {
            "StreamTube-1.0.3-linux-x86_64.tar.gz"
        };
        let official_url = format!("{}/download/{tag}/{good}", super::RELEASES_PAGE);
        let asset = |name: &str, url: &str, digest: serde_json::Value| serde_json::json!({ "name": name, "browser_download_url": url, "size": 5, "digest": digest });
        let digest = serde_json::json!(format!("sha256:{}", "AB".repeat(32)));
        let ok = pick_asset(tag, &[asset(good, &official_url, digest.clone())]).unwrap();
        assert_eq!(ok.sha256, "ab".repeat(32));
        for repo in [
            "example/foreign-project",
            "other/Stream-Tube-Desktop",
            "Avaneesh-Inamdar/Stream-Tube-Desktop",
            "ipapplus/Stream-Tube-Arabic",
            "ipapplus/Stream-Tube-Desktop-fork",
        ] {
            let url = format!("https://github.com/{repo}/releases/download/{tag}/{good}");
            assert!(pick_asset(tag, &[asset(good, &url, digest.clone())]).is_none());
        }
        assert!(pick_asset("v1.0.4", &[asset(good, &official_url, digest.clone())]).is_none());
        assert!(pick_asset(tag, &[asset(&format!("../{good}"), &official_url, digest)]).is_none());
        for invalid in [serde_json::Value::Null, serde_json::json!("sha256:wrong")] {
            assert!(pick_asset(tag, &[asset(good, &official_url, invalid)]).is_none());
        }
    }
}
