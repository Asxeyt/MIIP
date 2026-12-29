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

Both players follow these steps.

**1. Install a mod loader**

Choose one loader and one Minecraft version together. Both of you need the same ones.

- [Forge](https://files.minecraftforge.net/) (the one to use for 1.12.2)
- [Fabric](https://fabricmc.net/use/installer/)
- [NeoForge](https://neoforged.net/)

Run the installer, choose **Install client** (or the **Client** tab on Fabric) and finish. If your launcher can install Forge or Fabric itself, you can use that instead. Start the game once with the new profile, then close it.

**2. Download the right MIIP file**

Open the [latest release](https://github.com/Asxeyt/MIIP/releases/latest), expand **Assets** and download the file that matches your loader and Minecraft version:

| You play | Download |
|---|---|
| Forge 1.12.2 | `MIIP-forge-1.12.2-0.1.0.jar` |
| Forge 1.20.1 | `MIIP-forge-1.20.1-0.1.0.jar` |
| Fabric 1.21.1 | `MIIP-fabric-1.21.1-0.1.0.jar` |

Do not open or unzip the jar, and do not download "Source code".

**3. Put it in the mods folder**

1. Press `Windows + R`, type `%APPDATA%\.minecraft` and press Enter.
2. Open the `mods` folder. If there isn't one, create a folder named `mods`.
3. Move the jar into it. Keep only one MIIP file there.

If your launcher uses a different game folder, use the `mods` folder inside that one.

**4. Start the game**

Select the Forge, Fabric or NeoForge profile in your launcher and press Play. A **MIIP** button appears in the top right of the main menu.

### If something goes wrong

- **No MIIP button:** check that you started the modded profile, and that the loader and Minecraft version in the file name match yours.
- **The game crashes at startup:** the jar is probably for another version. Also see [Known issues](#known-issues).
- **Your friend can't join:** check that you both have the same Minecraft version, loader and mods, and that your world is open.
- **Windows Firewall asks for permission:** allow Java on private networks.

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
