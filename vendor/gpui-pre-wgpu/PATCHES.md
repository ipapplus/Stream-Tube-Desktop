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
