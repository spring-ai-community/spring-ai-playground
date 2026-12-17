---
description: Tutorial 32 - write a Tool Studio tool with the safety.doc, safety.image and safety.archive helpers that reads a PDF page, resizes an image and zips both, give it file access, read its reason codes, publish it and run it from chat behind an approval.
---

# Tutorial 32 - Build a Tool with the Document, Archive and Image Helpers

**Time** 12 min · **Difficulty** ★★☆ · **Surfaces** Tool Studio + Agentic Chat

!!! abstract "Goal"
    The default file tools are built on a few helpers that any tool can call: `safety.doc` for documents, `safety.image` for pictures and `safety.archive` for zip files. You write one tool, `buildHandout`, that takes a PDF and an image, pulls the text of one page, makes a small cover picture and zips both into a handout. On the way you give it the file access it needs, see its risk level go up, read the error a wrong page number gives, and run it from chat behind an approval. [Tool Studio - Built-in JavaScript Helpers](../features/tool-studio/index.md#built-in-javascript-helpers) lists every helper.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)).
- A PDF with a text layer and a PNG or JPEG picture. Copy them into the app's **working directory** as `quarterly-report.pdf` and `cover.png`. The working directory is `~/spring-ai-playground/workspace` when you start the app from the jar, and `~/Library/Application Support/Spring AI Playground/spring-ai-playground/workspace` for the desktop app on macOS.
- For section 6, a chat model that calls tools.

## 1. See how a default tool does it { #read }

Open **Tool Studio** and click `readPdfPages` in the left rail. Its code is a few lines around `safety.doc.pdfInfo` and `safety.doc.pdfText`, and its chip reads **File read L3**: the tool may read files, so it starts at level 3. Every default tool in [Files & Documents](../features/default-tools/files.md) is written this way. Use **Copy And New Tool** when you want to start from one of them.

## 2. Create the tool { #create }

Click **New Tool**. Name it `buildHandout` with the description *"Builds a handout from one PDF page and a cover image, zipped together."* Add three parameters:

| Name | Type | Required | Test Value |
|---|---|---|---|
| `pdfPath` | STRING | yes | `quarterly-report.pdf` |
| `imagePath` | STRING | yes | `cover.png` |
| `page` | INTEGER | no | `1` |

Describe each parameter in plain words, such as *"Path to the PDF"*, without example paths. A small model copies an example like `reports/q3.pdf` into its call instead of asking.

Paste this into the code editor:

```javascript
if (typeof pdfPath !== 'string' || pdfPath.trim() === '') throw new Error('pdfPath required');
if (typeof imagePath !== 'string' || imagePath.trim() === '') throw new Error('imagePath required');
const firstPage = page ?? 1;
const info = safety.doc.pdfInfo(pdfPath);
const pages = safety.doc.pdfText(pdfPath, firstPage, firstPage);
safety.fs.writeText('handout/page.txt', pages.text);
const cover = safety.image.resize(imagePath, 'handout/cover.png', 400, null);
const bundle = safety.archive.zip(['handout'], 'handout.zip');
return { title: info.title, totalPages: pages.totalPages, page: firstPage, excerpt: pages.text.slice(0, 200),
  cover: { width: cover.width, height: cover.height, bytes: cover.bytes },
  zip: { path: bundle.path, entries: bundle.entries, bytes: bundle.bytes } };
```

| Line | Helper | What it does |
|---|---|---|
| `pdfInfo` | `safety.doc` | Title, author and page count from the PDF's metadata |
| `pdfText` | `safety.doc` | The text of a page range, with the total page count |
| `writeText` | `safety.fs` | Writes the page text, creating `handout/` |
| `resize` | `safety.image` | Writes a copy whose longer side is at most 400 pixels, keeping the aspect ratio; `null` takes the format from the file extension |
| `zip` | `safety.archive` | Zips the `handout` folder into `handout.zip` |

Relative paths resolve under the working directory. Reads may reach anywhere under your home folder; writes stay inside the working directory.

## 3. Give it file access { #sandbox }

Click **Test Run**. It fails, and the chip next to **Sandbox & Capabilities** reads **Locked L0**: the tool has no file access yet, so the file helpers are not there at all. The Debug Console logs `[SECURITY] sandbox: file-access-off` and says `safety.doc.pdfInfo needs file access: set Filesystem mode to read or read+write in this tool's sandbox.` A write helper such as `safety.doc.writeDocx` fails the same way when Filesystem mode is `read`, with `file-write-off`, and asks for `read+write`.

Open **Sandbox & Capabilities** and set **Filesystem mode (safety.fs)** to **read+write**. The chip changes to **File write L4**, because the tool now writes files. **Human-in-the-loop** switches to **Required** on its own, so every call from an AI waits for your approval.

![The Sandbox and Capabilities pane of buildHandout: Filesystem set to read+write, the File write L4 chip and Human-in-the-loop Required](../assets/images/tutorials/tutorial-32-sandbox.png)
*The level follows what the tool may do, not what it happens to do on one run.*

## 4. Test it { #test }

Click **Test Run** again. The Debug Console reports **Success** in well under a second and prints the result:

```text
Result:
{title=Quarterly Report, totalPages=3, page=1, excerpt=Quarterly Report ..., cover={width=400, height=250, bytes=1519}, zip={path=/Users/you/spring-ai-playground/workspace/handout.zip, entries=3, bytes=1584}}
```

Your title, text and sizes come from your files. The cover keeps the picture's shape: a 1600 x 1000 picture becomes 400 x 250. The zip's `path` is the full path of the file written, and its `bytes` is the total of what went in; the file on disk is smaller. Look in the working directory: `handout/page.txt`, `handout/cover.png` and `handout.zip` are there.

## 5. Read the error for a wrong page { #error }

Set the `page` Test Value to `9` and click **Test Run**. The run fails with:

```text
[INVALID_INPUT] safety.doc.pdfText: invalid-start-page
```

and the message `startPage must be between 1 and 3`. Every helper fails with a short code like `invalid-start-page`, so a model, or your own code, can tell what went wrong without parsing a sentence. Set `page` back to `1`.

## 6. Publish it and run it from chat { #publish }

Click **Test & Publish**. The tool earns its Local Pass, appears in the list, and the button now reads **Test & Update**.

Open **Agentic Chat**, start a new chat and send, with the full paths of your two files:

*"Use buildHandout with pdfPath /Users/you/spring-ai-playground/workspace/quarterly-report.pdf, imagePath /Users/you/spring-ai-playground/workspace/cover.png and page 2. Quote the excerpt."*

!!! warning "Use full paths in chat"
    In a chat, relative paths resolve under that chat's own folder, `workspace/<conversationId>/` (a folder named like `Chat-<id>`), not the working directory. `quarterly-report.pdf` alone fails there with `not a regular file`. Give full paths for files you put in the working directory yourself.

An approval dialog shows the tool, its level **L4 - High** and the arguments. Click **Decline** once: the model is told the tool was not run. Ask again and click **Approve**: the model quotes page 2, and `handout.zip` is written to the chat's own folder.

## 7. Reload { #reload }

Reload **Tool Studio** and open `buildHandout`. The parameters, the read+write file access, **Required** approval and the code are all kept.

## What you learned { #recap }

- **The default tools' helpers are yours too.** `safety.doc`, `safety.image` and `safety.archive` read documents, resize pictures and zip files without any Java.
- **File access is opt-in and sets the level.** Off by default; read is L3, read and write is L4.
- **Errors carry a short reason code.** `invalid-start-page` says what was wrong.
- **Chat runs it behind your approval.** Relative paths there point into the chat's own folder.

## Next steps

- [Safe Tool Specification, section 8.3](../safe-tool-specification.md#83-the-safety-helper-surface) - every helper's arguments, limits and reason codes.
- [Default Tools - Files & Documents](../features/default-tools/files.md#images-and-archives) - the default tools built on the same helpers.
- [Tutorial 24](24-documents-to-spreadsheet.md) - the default document tools turning invoices into a spreadsheet.
- [Tutorial 11](11-human-approval.md) - more on the approval dialog in chat.
