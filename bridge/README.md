# Claude bridge

A small service the phone app can ask instead of the Anthropic API. It runs Claude
Code, so answers can use your claude.ai connectors (calendar, Drive, Home Assistant)
and count against your Claude plan rather than API credit.

## Run it

Needs Node 18+ and Claude Code, logged in with your claude.ai account (`claude`, then
`/login`). `claude mcp list` should show your connectors.

    node bridge/bridge.mjs

It listens on `127.0.0.1:8787` and creates a token in `~/.rokid-bridge/token`.

| Variable | Default | Meaning |
|---|---|---|
| `BRIDGE_PORT` | `8787` | Port |
| `BRIDGE_HOST` | `127.0.0.1` | Address to listen on |
| `BRIDGE_MODEL` | `haiku` | Model; `sonnet` is smarter, slower and uses more of your limit |
| `BRIDGE_TOKEN` | file above | Token the app must send (32+ characters) |

## Reach it from the phone

The app only accepts an `https://` address. Put the bridge behind an HTTPS proxy or a
private network such as a VPN; then enter that address and the token in the app, under
**Claude bridge**.

## What it can do

Only the tools in `allowed-tools.json`, all read-only. There are no file, shell or web
tools, and anything else is refused. Allow rules in your own Claude Code user settings
also apply, so keep write tools out of those on the machine that runs this.

Anyone holding the token can ask about your calendar, files and home. Treat it like a
password; delete the token file and restart to replace it.

Follow-up questions within 10 minutes continue the same conversation. Conversations,
including what the tools returned, are saved by Claude Code on that machine.

## Test

    node --test bridge/bridge.test.mjs
