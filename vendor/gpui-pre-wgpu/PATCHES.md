# Patches to `gpui-pre-wgpu`

Copy of [gpui-pre-wgpu 0.3.12](https://crates.io/crates/gpui-pre-wgpu)
(Zed's `gpui_wgpu` crate, Apache-2.0) with one fix in `src/cosmic_text_system.rs`:
right-to-left lines (Arabic, Hebrew, ...) need visual left-to-right glyph ordering.

- `CosmicTextSystem::layout_line_no_separators`: uses `cosmic_text::Wrap::Word` with
  unconstrained width so `cosmic-text` 0.19 does not drop leading spans of the
  opposite direction (such as Western numerals in Arabic metric labels). Groups
  glyphs sharing a pen position so base glyphs stay before attached marks in RTL
  clusters for wrapping and caret lookup, reverses visual group order for RTL lines,
  and applies `(x_offset, -y_offset)` glyph positioning before scale quantization.

## Japanese and Korean CJK fallback

- `CosmicTextSystem::new`: cosmic-text 0.19 chooses the Han fallback face by an
  exact locale match (`"ja"`, `"ko"`), so a system locale with a region such as
  `ja-JP` fell through to Noto Sans CJK SC and kanji were drawn with Simplified
  Chinese glyph shapes. The locale is reduced to `ja` / `ko` before the font
  system is built. Fixed upstream in pop-os/cosmic-text#522 (not yet released).
