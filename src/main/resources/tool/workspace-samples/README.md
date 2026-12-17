# Spring AI Playground - Sample Workspace

This directory was seeded on first launch so the built-in **file tools** have
something to read out of the box.

## TODO
- Try `readTextFile`: pass `path = README.md`.
- Try `grepFile`: pass `pattern = TODO|FIXME` and `path = README.md`.
- Try `findFiles`: pass `dir = .` and `glob = *.md`.
- Try `sliceFile`: pass `path = README.md`, `start = 0`, `end = 10`.

## Sample files
- `data.csv`, `uploads/data.csv`: two versions of one table, for `profileCsvFile` and `diffFiles`.
- `data.json`: for `queryJsonFile`.
- `sample.pdf`, `sample.docx`, `sample.xlsx`: for `readPdfPages`, `extractDocumentText`, `readSpreadsheet`.
- `sample.png`, `sample.zip`, `sample.eml`, `sample.ipynb`: for `getImageMetadata`, `listArchiveEntries`,
  `readEmailFile`, `readNotebook`.

## FIXME
Replace this placeholder content with your own notes. A sample file you
delete is put back the next time the app starts; one you edit is left alone.

## Notes
The base directory is controlled by
`spring.ai.playground.tool-studio.fs.base-path` (or the
`SPRING_AI_PLAYGROUND_TOOL_STUDIO_FS_BASE_PATH` environment variable). File tools resolve
relative paths against this directory. Writes stay inside it, and reads are
limited to the readable roots (your home directory by default); `..`
traversal outside those roots is rejected.
