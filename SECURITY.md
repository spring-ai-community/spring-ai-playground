# Security Policy

## Supported versions

Security fixes go into the latest milestone release and the `main` branch. Older milestones do not get fixes; upgrade to the latest release.

| Version | Supported |
|---|---|
| Latest milestone (currently 0.2.0-M15) | Yes |
| Earlier milestones | No |

## Reporting a vulnerability

Please do not report a vulnerability in a public issue, discussion or pull request.

Report it privately on GitHub instead: open the repository's **Security** tab and click **Report a vulnerability**, or go straight to [the new advisory form](https://github.com/spring-ai-community/spring-ai-playground/security/advisories/new). Only you and the maintainers can see the report.

Please include:

- the version, your operating system and how you run it (desktop app, jar, Docker image, or a server shipped with Shipyard);
- the steps or a small proof of concept that shows the problem;
- what an attacker can do with it, and what they need first (for example network access to the port, a bearer token, or a tool you approved).

## What happens next

This project is maintained by one person, so responses are best effort. You will get a reply once the report has been read. If it is confirmed, the fix ships in a release, and a GitHub security advisory describes it with credit to you unless you prefer not to be named. Please keep the details private until that release is out.

## Scope

Report anything that breaks a protection the app claims to provide, for example:

- running code outside the Tool Studio sandbox, or getting past its class, file or network rules;
- running a tool or a management action without the human approval it requires;
- reaching the built-in MCP server, the management tools or a locked console without the bearer token;
- reading a stored secret or token where the app says it is masked or encrypted;
- getting a changed default tool or shipped bundle past the integrity check.

These are not vulnerabilities in this project:

- The sandbox runs in the same process as the app and is not complete isolation. To run tool code you do not trust, put the app in a container or a virtual machine; see [Isolation tiers](https://spring-ai-community.github.io/spring-ai-playground/safety-architecture/#isolation-tiers).
- Risks you accept through configuration, such as a server without a bearer token on a public network, an open port, or a tool you approved.
- Problems in third-party MCP servers, models or services, and in entries of the MCP Registry. Report those to their own projects.
