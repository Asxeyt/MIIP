# MIIP

**Play in your own Minecraft world with friends. No port forwarding, no server to rent.**

MIIP is a client-side mod. Add a friend with a code, press **Invite**, and they join your singleplayer world over a direct, encrypted connection.

[**Download**](https://github.com/Asxeyt/MIIP/releases/latest) · [Türkçe](README.tr.md)

## Features

- **Friends list**: add someone once with their code and see when they are online.
- **One-click invites**: open your world, invite a friend, and they press Join.
- **Chat**: message friends from the main menu or in game.
- **Peer-to-peer**: game traffic goes straight between the two computers whenever the network allows it.
- **Single file**: no Fabric API or other dependencies.
- **English and Turkish** interface.

## Supported versions

| Loader | Minecraft versions |
|---|---|
| Forge | 1.12.2, and 1.14.4 to 26.4.1 (except 1.16, 1.17, 1.20.5 and 1.21.2, which Forge never supported) |
| Fabric | 1.14.4 to 26.4.1 |
| NeoForge | 1.20.2 to 26.4.1 |

MIIP needs 64-bit Windows and 64-bit Java.

> **Status: 0.1.0, first release.** Every version was tested with two players on macOS using test builds. The mod has not yet been tested on Windows or between two separate home networks. Please [open an issue](https://github.com/Asxeyt/MIIP/issues) if something breaks.

## Install

1. Both players install the same Minecraft version and the same mod loader.
2. Download `MIIP-<loader>-<minecraft version>-0.1.0.jar` from [Releases](https://github.com/Asxeyt/MIIP/releases/latest), or open the [branch](https://github.com/Asxeyt/MIIP/branches/all) named after your Minecraft version.
3. Put the jar in `.minecraft/mods` and start the game.

## Play together

1. Click **MIIP** in the top right of the main menu, then copy your code and send it to your friend.
2. Your friend chooses **Add friend** and pastes the code. Accept the request.
3. Open your world, press Esc, then choose **MIIP** and **Invite**.
4. Your friend presses **Join**.

## How it works

MIIP connects players with [iroh](https://github.com/n0-computer/iroh). Iroh's public servers help the two computers find each other. If a direct connection is not possible, traffic goes through its public relays, which are slow and may not be fast enough to play on.

## Security and privacy

- Only friends you have added can join through MIIP. Friends can see your IP address.
- While **Allow offline accounts** is on, which is the default, Minecraft does not verify accounts. Anyone on your local network can then join the open world under any name. Turn it off on shared networks.
- The `key` in `%APPDATA%\MIIP\miip.properties` is your identity. Never share it.

## Known issues

- Forge 1.16.3 and 1.16.4 crash at startup on Java 8u321 and later, even without mods. Use 1.16.5 or an older Java 8.
- NeoForge for 26.1 and 26.1.1 is still in beta.

## Repository layout

| Where | What |
|---|---|
| `main` | Source code |
| Branches such as `1.12.2` or `1.21.1` | Ready-to-use jars for that Minecraft version |
| Tags such as `v0.1.0` | MIIP releases |

<details>
<summary>Building from source</summary>

- `native/`: peer-to-peer layer in Rust
- `core/`: shared Java 8 core and interface
- `versions/modern/`: Minecraft 1.14.4 and later, one source tree adapted with `//#if MC >= 12005` comments
- `versions/forge-1.12.2/`: Minecraft 1.12.2

The build scripts expect Rust, Zig and Gradle 9.9.4 in `.toolchain/`, plus JDK 25. Run `native/build.sh`, then `./build-all.sh`. The jars are written to `dist/`, and `dev/check-dist.py` checks them.

</details>

## License

[MIT](LICENSE). Bundled libraries are listed in [THIRD_PARTY_LICENSES.txt](THIRD_PARTY_LICENSES.txt).

MIIP is not affiliated with Mojang or Microsoft. Minecraft is a trademark of Microsoft.
