# Contributing to Spring AI Playground

Thanks for your interest in the project. Spring AI Playground is maintainer-driven. The README section [Contributing & Scope](README.md#contributing--scope) decides what is in scope and what is not. This page explains how to contribute within that scope.

## How to contribute today

- **Report a bug.** Use the **Bug Report** issue template: what went wrong, the steps to reproduce it, and the version and environment (app version, how you run it, OS).
- **Report a docs problem.** Use the **Documentation Issue** template for an error, missing information or an unclear explanation you cannot fix yourself. Give the page URL.
- **Fix the docs.** Open a PR against `docs/` for a targeted fix: a typo, a wrong statement, a broken link. Check commands, paths and version numbers against the current code. Open a Discussion first for README changes or new sections.
- **Ask or share.** Use [GitHub Discussions](https://github.com/spring-ai-community/spring-ai-playground/discussions): Q&A for questions, Show and tell for tools, setups and examples you built. Questions are not Issues.

Anything else is out of scope for now, including code PRs, tool PRs and feature proposals; the full list is under Out of Scope in the README.

## Tools

Tool PRs are not accepted, and that covers presets too. [MCP servers](#mcp-servers) have their own path.

0.2.0-M14 announced a plan to accept local tools from outside contributors. We dropped that plan. An AI agent now writes a working tool in minutes, so writing a tool is no longer the hard part; checking it is, and a tool that ships inside the app has to be checked by the people who ship it. The maintainer writes the bundled tools with AI agents and checks every one before it ships. [How these tools are made and checked](https://spring-ai-community.github.io/spring-ai-playground/features/default-tools/#how-tools-are-checked) lists what the build verifies.

What you can do instead:

- **Build your own.** Tool Studio runs your tool under the same sandbox, Risk Level and Local Pass as the bundled ones, and nothing leaves your machine.
- **Share it.** Post the tool (its JavaScript, parameters and sandbox settings) in Discussions under Show and tell so others can recreate it in Tool Studio.
- **Report a broken bundled tool.** Use the Bug Report template; a remote service that changed its API counts.
- **Say which tool you miss.** Open a Discussion. We read them, but we may not act on every request.

## MCP servers

PRs that add a server to the default MCP catalog are not accepted. Since 0.2.0-M15 the app searches the official [MCP Registry](https://registry.modelcontextprotocol.io), so a server does not need a catalog entry to be found and added.

- **You publish a server.** List it in the MCP Registry with a `server.json` ([how to publish](https://modelcontextprotocol.io/registry/quickstart)). People can then find it by name in the app's MCP Server screen and add it with its connection form filled in.
- **You want to use a server.** Search for it in [MCP Registry Search](https://spring-ai-community.github.io/spring-ai-playground/features/mcp-server/registry/), or enter its address yourself.
- **A catalog entry is broken.** Use the Bug Report template.

The catalog stays a short list that the maintainer picks and checks.
