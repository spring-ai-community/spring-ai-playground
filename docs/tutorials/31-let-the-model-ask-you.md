---
description: Tutorial 31 - let a chat model ask you a multiple-choice question with askUserChoice, answer it with an option, your own words or Skip, and get an image card with a download button from generateQrCode.
---

# Tutorial 31 - Let the Model Ask You: Choice Questions and Image Cards

**Time** 6 min · **Difficulty** ★☆☆ · **Surfaces** Agentic Chat

!!! abstract "Goal"
    A model that guesses what you want wastes a turn. With [`askUserChoice`](../features/default-tools/agent.md#askUserChoice) it stops and asks you, in a dialog with a few options, and continues with your answer. You answer one question with an option, one in your own words and one with **Skip**. Then a tool hands back an image, a QR code, as a card you can download. Both stay in the conversation after a reload.

## What you need { #prerequisites }

- Spring AI Playground running (see [Getting Started](../getting-started/index.md)).
- A chat model that calls tools. The outputs here come from the default `qwen3.5:4b` with the thinking selector in the bottom bar set to **Off**.

Both tools used here are default tools at level **L0**: they need no key and no approval.

## 1. Ask for a choice { #ask }

Open **Agentic Chat**, start a new chat and send:

*"Help me plan a weekend trip from Seoul. Use the askUserChoice tool to ask me which city I prefer, with the options Busan, Gangneung and Jeonju, then suggest a two-day plan for my pick."*

!!! tip "Name the tool"
    A small model often just writes the question as text. Naming `askUserChoice` in the prompt makes it open the dialog. Larger models pick the tool on their own more often.

A dialog opens over the chat. Its title is the short header the model wrote, such as `Weekend Trip Destination`, or **Question from the assistant** when it wrote none:

![The choice dialog over the chat, titled Question from the assistant: the question, three city options each with a short description, Skip, a countdown, and Submit, disabled until an option is picked](../assets/images/tutorials/tutorial-31-choice-dialog.png)
*The turn waits for you. The countdown is the shared approval wait, three minutes by default.*

**Submit** stays disabled until you pick something. Pick **Gangneung** and click **Submit**. The model receives:

```json
{"answered":true,"selected":["Gangneung"]}
```

and writes the plan for Gangneung.

## 2. Answer in your own words { #other }

Send:

*"Use askUserChoice again to ask which kind of food I want there, options Seafood and Tofu, and let me type my own answer too. Then name one dish."*

This time the dialog has an **Other** option. Pick it, and a **Your answer** field appears; **Submit** stays disabled while it is empty. Type `Buckwheat noodles` and submit. The model receives your words:

```json
{"answered":true,"selected":[],"otherText":"Buckwheat noodles"}
```

## 3. Skip a question { #skip }

Ask one more question the same way and click **Skip**. The model is told that you dismissed it and is asked not to ask again:

```json
{"answered":false,"reason":"dismissed", ...}
```

The model finishes the turn without your choice. Letting the countdown run out works the same way, with the reason `timeout`.

## 4. Get an image card { #image }

Start a new chat and send:

*"Make a QR code for https://spring-ai-community.github.io/spring-ai-playground/ so I can open the docs on my phone."*

The model calls [`generateQrCode`](../features/default-tools/visualization.md#generateQrCode), and the answer carries an image card:

![A QR code image card in the chat with an SVG download chip in its header](../assets/images/tutorials/tutorial-31-image-card.png)

Point your phone's camera at the screen: it opens the docs. The **SVG** chip in the card's header saves the image as an SVG file. Any tool, including one you write in Tool Studio, can return an image card the same way, as a PNG, JPEG, WebP or SVG `data:` URL of up to 2 MB.

## 5. Reload { #reload }

Reload the page and open each chat from **History**. The QR card is back and still scans, and the trip chat shows your answers where the dialogs were.

## What you learned { #recap }

- **The model can ask instead of guessing.** `askUserChoice` opens a dialog and waits for you, up to the shared approval wait.
- **Three ways to answer.** An option, your own words under **Other**, or **Skip**; the model is told which.
- **Small models need the tool's name.** Say `askUserChoice` in the prompt.
- **Tools can hand back images.** The card has a download button and stays in the saved chat.

## Next steps

- [Default Tools - Agent](../features/default-tools/agent.md#talking-with-you) - `askUserChoice`, `requestFileUpload` and `describeImage`.
- [Agentic Chat - Action cards](../features/agentic-chat/index.md#action-cards) - every card a tool can render.
- [Tutorial 13](13-upload-a-file.md) - the other tool that pauses for you: a file upload.
- [Tutorial 32](32-build-a-document-tool.md) - write your own tool with the document, archive and image helpers.
