---
description: Tutorial 24 - point a local model at a folder of PDF and Word invoices; it extracts the text of each one with extractDocumentText and writes a single Excel summary with writeSpreadsheet, after you approve the write.
---

# Tutorial 24 - Documents to a Spreadsheet

**Time** 8 min · **Difficulty** ★★☆ · **Surfaces** Agentic Chat

!!! abstract "Goal"
    Turn a folder of documents into one table without uploading anything. The model lists the folder, reads each PDF and Word file in the JVM with [`extractDocumentText`](../features/default-tools/files.md#extractDocumentText), and writes `invoices.xlsx` with [`writeSpreadsheet`](../features/default-tools/files.md#writeSpreadsheet). Reading needs no approval; the write asks first.

## Before you start

- Put a few invoices in a folder in your home directory, for example `~/Documents/invoices`. Any PDF or Word files work. The run below uses three short invoices: two PDFs and one `.docx`.
- Open **Agentic Chat** and keep the default **Dynamic - searching all tools** selector. Set thinking to **Off**.
- Use a model that can chain several tool calls. The run below uses `gemma4:12b` (click the **gear** icon, change **Model**, then **Apply & New Chat**).

!!! tip "Model choice matters for this one"
    The task takes nine tool calls in one turn. In our runs `qwen3.5:9b` sometimes asked for an upload instead of reading the folder, guessed file names, or left out the header row; `gemma4:12b` completed it the same way twice in a row.

## Steps

1. **Ask for the summary.** Use your folder's full path:

    ```text
    The folder /Users/you/Documents/invoices holds a few invoices (PDF and Word). They are already on disk, so do not ask me to upload anything. Read each one and write an Excel file invoices.xlsx in the working directory: a header row File, Vendor, Invoice number, Date, Total, then one row per invoice.
    ```

    Saying the files are already on disk matters: otherwise a model may reach for `requestFileUpload` and open an upload dialog instead.

2. **Watch it read.** The model calls `listAllowedDirectories` to learn where it may read and write, `listDir` on your folder, then `extractDocumentText` once per file. These only read (**L3**), so they run without a dialog.

3. **Approve the write.** When it has the data, the chat pauses on the `writeSpreadsheet` call:

    ![The Tool approval required dialog for writeSpreadsheet - an L4 - High chip and the full arguments: path invoices.xlsx and one sheet named Invoices with a header row File, Vendor, Invoice number, Date, Total followed by one row per invoice](../assets/images/tutorials/tutorial-24-approval.png){ width="470" }
    *The dialog shows every row that will be written, so a wrong vendor or total is visible before the file exists.*

    Check the rows and click **Approve**. The model answers with a short summary. In this run the whole turn took 137 seconds.

    ![The answer after approval - a folded MCP TOOLS row with 9 calls (toolSearchTool, listAllowedDirectories, listDir, extractDocumentText, writeSpreadsheet), the run meta 137.0s and 23,246 tokens, and a summary listing the three vendors with invoice numbers, dates and totals](../assets/images/tutorials/tutorial-24-summary.png)

4. **Read the file back.** Send `Read invoices.xlsx back and show its rows as a table.` The model calls [`readSpreadsheet`](../features/default-tools/files.md#readSpreadsheet) and shows what is actually in the file:

    ![A table with the columns File, Vendor, Invoice number, Date and Total and one row each for blue-harbor-cloud.pdf, hanbit-catering.docx and northwind-office-supply.pdf](../assets/images/tutorials/tutorial-24-table.png)
    *Reading the file back checks the real workbook, not the model's memory of what it meant to write.*

5. **Open it in Excel.** The file is in this conversation's folder, `workspace/<conversationId>/invoices.xlsx`, under the app home: `~/spring-ai-playground/` when you start the app from the jar, and `~/Library/Application Support/Spring AI Playground/spring-ai-playground/` for the desktop app on macOS. The header row is bold and frozen, because the model asked for a header row (`header: true`).

## What to observe

- **No upload, no external program.** The documents never leave your machine. `extractDocumentText` parses PDF, Word, Excel, PowerPoint, HWP, OpenDocument, EPUB, RTF, HTML and e-mail files inside the JVM; scanned pages without a text layer come back empty (there is no OCR).
- **One approval for one write.** Nine tool calls ran, and only the one that creates a file asked. Decline it and nothing is written.
- **Values keep the type the model sends.** The totals arrived as text (`"450.00"`) because the model quoted them. Ask for numeric totals if you want to sum them in Excel.
- **A wrong shape is refused, not guessed.** If a model wraps the rows in an extra array, `writeSpreadsheet` refuses the call with an error that names the expected shape, instead of writing a broken sheet. The model can then retry with the right arguments.

!!! tip "Why this matters"
    Receipts, contracts, reports and statements usually arrive as documents, and copying their numbers into a sheet by hand is slow and error-prone. Here a local model does the reading and typing, the sandbox keeps the writes in one folder, and you check every row before you approve the one write. More document tools (page ranges, spreadsheets, e-mail files, archives, Word output) are on [Files & Documents](../features/default-tools/files.md#documents).
