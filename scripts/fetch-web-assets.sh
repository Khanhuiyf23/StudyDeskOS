#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PDF_VENDOR="$ROOT_DIR/app/src/main/assets/pdfjs/vendor"
NOTES_VENDOR="$ROOT_DIR/app/src/main/assets/notes/vendor"
KATEX_FONTS="$NOTES_VENDOR/fonts"

mkdir -p "$PDF_VENDOR" "$KATEX_FONTS"

download() {
  local url="$1"
  local dest="$2"
  echo "Downloading $url -> $dest"
  curl -fsSL --retry 3 --retry-delay 2 "$url" -o "$dest"
}

echo "=== Fetching offline PDF.js v3.11.174 ==="
download "https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.min.js" "$PDF_VENDOR/pdf.min.js"
download "https://cdn.jsdelivr.net/npm/pdfjs-dist@3.11.174/build/pdf.worker.min.js" "$PDF_VENDOR/pdf.worker.min.js"

echo "=== Fetching offline Marked v12.0.2 & KaTeX v0.16.11 ==="
download "https://cdn.jsdelivr.net/npm/marked@12.0.2/marked.min.js" "$NOTES_VENDOR/marked.min.js"
download "https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js" "$NOTES_VENDOR/katex.min.js"
download "https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css" "$NOTES_VENDOR/katex.min.css"

for font in \
  KaTeX_Main-Regular.woff2 \
  KaTeX_Main-Bold.woff2 \
  KaTeX_Main-Italic.woff2 \
  KaTeX_Math-Italic.woff2 \
  KaTeX_Math-BoldItalic.woff2 \
  KaTeX_AMS-Regular.woff2 \
  KaTeX_Caligraphic-Regular.woff2 \
  KaTeX_Size1-Regular.woff2 \
  KaTeX_Size2-Regular.woff2 \
  KaTeX_Size3-Regular.woff2 \
  KaTeX_Size4-Regular.woff2 \
  KaTeX_Typewriter-Regular.woff2; do
  download "https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/fonts/$font" "$KATEX_FONTS/$font"
done

echo "=== Offline web assets bundled successfully ==="
