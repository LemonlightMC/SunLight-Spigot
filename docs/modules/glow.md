---
description: "Guide to the Glow module in SunLight for Minecraft servers, covering commands, permissions, configuration, features, and usage for admins and players."
---

# Glow

Gives players a glowing outline with static or phased (animated) color effects, GUI controls, presets/phases management, and nametag integration via TAB.

* **Module ID:** `glow`
* **Display name:** `Glow`
* **Module directory:** `moduleImpl/glow/`
* **Provider ID:** `glow`

## Commands

> Configurable in `commands/glow.yml`.

| Command                               | Permission                          | Description                                                                     | Usage / notes                                     |
| ------------------------------------- | ----------------------------------- | ------------------------------------------------------------------------------- | ------------------------------------------------- |
| `/glow` (root)                        | `sunlight.glow.command.glow.root`   | Open the glow menu.                                                             |                                                   |
| `/glow color <color/effect> [target]` | `sunlight.glow.command.glow.color`  | Set glow color/effect.                                                          | `.others` variant available for targeting others. |
| `/glow clear [target]` (unglow)       | `sunlight.glow.command.glow.clear`  | Remove glow.                                                                    | `.others` variant available.                      |
| `/glow list`                          | `sunlight.glow.command.glow.list`   | List available glow colors/effects.                                             | Shortcut: `/glowlist`.                            |
| `/glow on [target]`                   | `sunlight.glow.command.glow.on`     | Enable glow state.                                                              | Shortcut: `/glow-on`. `.others` variant available.|
| `/glow off [target]`                  | `sunlight.glow.command.glow.off`    | Disable glow state.                                                             | Shortcut: `/glow-off`. `.others` variant available.|
| `/glow phase ...`                     | `sunlight.glow.command.glow.phase`  | Manage phased effects (`create`, `add`, `remove`, `duration`, `clear`, `list`). | Admin/management command group.                   |
| `/glow preset ...`                    | `sunlight.glow.command.glow.preset` | Manage presets (`load`, `save`, `delete`, `list`).                              | Admin/management command group.                   |
| `/glowlist`                           | `sunlight.glow.command.glow.list`   | List available glow colors/effects.                                             | Shortcut for `/glow list`.                        |
| `/glow-on [target]`                   | `sunlight.glow.command.glow.on`     | Enable glow state.                                                              | Shortcut for `/glow on`. `.others` variant available. |
| `/glow-off [target]`                  | `sunlight.glow.command.glow.off`    | Disable glow state.                                                             | Shortcut for `/glow off`. `.others` variant available. |

> Exact subcommand arguments for phase/preset operations are defined in `GlowCommandProvider`.

## Permissions

| Permission                          | Description                                         |
| ----------------------------------- | --------------------------------------------------- |
| `sunlight.glow.command.glow.root`   | Glow root command                                   |
| `sunlight.glow.command.glow.color`  | Set glow color/effect                               |
| `sunlight.glow.command.glow.clear`  | Clear glow                                          |
| `sunlight.glow.command.glow.list`   | List glow effects                                   |
| `sunlight.glow.command.glow.phase`  | Manage glow phases                                  |
| `sunlight.glow.command.glow.preset` | Manage glow presets                                 |
| `sunlight.glow.command.glow.on`     | Enable glow                                         |
| `sunlight.glow.command.glow.off`    | Disable glow                                        |
| `...others` variants                | Target other players (where registered by provider) |

## Configuration

Source: `moduleImpl/glow/GlowSettings.java`

* **Update interval:** controls how often phased/animated glow effects update.
* **Restore on join:** restores previous glow state/effect on player join.
* **Effects map:** defines configured effects, including:
  * `STATIC` effects
  * `PHASED` effects with phase sequences/timings

## Placeholders

All placeholders are registered under the `sunlight` PlaceholderAPI namespace (for example `%sunlight_glow_color_code%`).

| Placeholder | Description |
| --- | --- |
| `%sunlight_glow_state%` | Whether glow is enabled for the player (`yes`/`no`). |
| `%sunlight_glow_active%` | Whether glow is currently active (enabled and an effect is selected). |
| `%sunlight_glow_color%` | Selected glow effect display name. |
| `%sunlight_glow_color_name%` | Current phase vanilla color name (for example `red`). Empty when not active. |
| `%sunlight_glow_color_code%` | Current phase legacy color code (for example `§c`). Empty when not active. |
| `%sunlight_glow_color_hex%` | Current phase hex color (for example `#ff5555`). Empty when not active. |
| `%sunlight_glow_effect_id%` | Selected glow effect id. |
| `%sunlight_glow_effect_name%` | Selected glow effect display name. |
| `%sunlight_glow_effect_type%` | Selected effect type (`static` or `phased`). |
| `%sunlight_glow_animated%` | Whether the selected effect is animated. |
| `%sunlight_glow_phase%` | Current phase number (1-based). Empty when not active. |
| `%sunlight_glow_phase_count%` | Total number of phases in the selected effect. |

### Using Glow in TAB

To show the glow color directly in TAB (for example in the tablist or nametag format) without the Nametags module, put `%sunlight_glow_color_code%` where TAB expects a color code:

```yaml
# TAB config example
customtabname: "%sunlight_glow_color_code%%player%"
```

When the player has no active glow, the placeholder resolves to an empty string, so it does not affect formatting.

## GUI and implementation

* GUI/menu: `GlowMenu`
* Dialogs and handlers/listeners manage color selection, effect application, and state updates.
* Nametag color rendering integration is handled through TAB-related nametag systems (Glow/Nametags ecosystem).

## Important notes and limitations

* Glow appearance in nametags depends on TAB/Nametags integration being present and configured.
* Presets/phases allow reusable and animated glow styles for ranks, events, or cosmetics.

## Related documentation

- [Nametags module](../modules/nametags.md)
