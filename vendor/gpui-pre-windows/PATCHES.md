# gpui-pre-windows 0.3.12, patched

Copy of [gpui-pre-windows 0.3.12](https://crates.io/crates/gpui-pre-windows)
(Zed's `gpui_windows` crate, Apache-2.0) with one fix in `src/direct_write.rs`:
right-to-left text (Arabic, Hebrew, ...) needs visual glyph ordering.

- `DrawGlyphRun`: DirectWrite returns a right-to-left run (odd `bidiLevel`) in
  logical order. Using `unicode-bidi` on the `IDWriteTextFormat`, paragraph reading
  direction and trailing alignment are detected before layout, `GetMetrics` includes
  trailing whitespace in `LineLayout::width`, and native DirectWrite pen positions
  are preserved while keeping base glyphs before attached marks per RTL cluster so
  GPUI wraps at cluster anchors.
- Tabs are placed where the layout's hit test puts them.
- `StringIndexConverter::advance_to_utf16_ix` can move backwards.
- Tests: `rtl_runs_are_laid_out_right_to_left` and
  `mixed_arabic_paragraph_keeps_brand_and_date_in_reading_order` are present; the
  caret checks in `tabs_preserve_native_advances_and_cursor` skip right-to-left
  strings, since they assumed the old left-to-right layout.

The Windows event handler also translates native touchscreen pans into pixel scroll events. It keeps the pan attached to the control where the gesture started.

Windows with an explicit display are created on that display to keep restore sizes correct across monitors with different DPI.

The DirectX atlas keeps one emptied image texture as a spare instead of
releasing it, so a playing video (a new image every frame) reuses two textures
instead of creating and releasing one per frame.

`start_window_move` is implemented (upstream leaves it empty on Windows), so the
top bar can be dragged from its buttons and search field. It posts
`SC_MOVE | HTCAPTION` and, when that move loop ends, reports the left-button
release the loop consumed as a GPUI mouse up.

Every change is marked with "Stream Tube patch". Drop this folder and the
`[patch.crates-io]` entry in `Cargo.toml` once upstream handles bidi text and touchscreen scrolling.
