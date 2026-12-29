---
description: "Guide to the PTP module in SunLight for Minecraft servers, covering commands, permissions, configuration, features, and usage for admins and players."
---

# PTP (Player Teleports)

Player-to-player teleport request and invite system with accept/decline/cancel flow, toggles, timeout handling, cooldowns, costs, safety checks, and optional auto-accept integration.

* **Module ID:** `ptp`
* **Display name:** `PTP`
* **Module directory:** `moduleImpl/ptp/`
* **Provider ID:** `ptp`
* **Implementation:** `PTPCommands`, `PTPModule`, `TeleportRequest`

## Commands

> Configurable in `commands/ptp.yml`.

| Command | Aliases | Permission | Description | Usage / notes |
| --- | --- | --- | --- | --- |
| `/tpa <player>` | — | `sunlight.ptp.command.request` | Send a teleport-to-player request. | Target must be online/visible. |
| `/tpahere <player>` | `tphere` | `sunlight.ptp.command.invite` | Ask a player to teleport to you. | Target must be online/visible. |
| `/tpaaccept [player]` | `tpyes` | `sunlight.ptp.command.accept` | Accept a pending teleport request/invite. | `[player]` suggests pending request senders. |
| `/tpadeny [player]` | `tpno` | `sunlight.ptp.command.decline` | Decline a pending teleport request/invite. | `[player]` suggests pending request senders. |
| `/tpacancel [player]` | — | `sunlight.ptp.command.cancel` | Cancel an outgoing teleport request. | Cancels latest outgoing request if no player is given. |
| `/tparequests` | — | `sunlight.ptp.command.requests.list` | List pending incoming/outgoing requests. | Shows type and remaining time. |
| `/tpatoggle [on\|off\|toggle\|player]` | — | `sunlight.ptp.command.toggle` | Toggle receiving teleport requests. | Player name toggles that target (`sunlight.ptp.command.toggle.others`). |
| `/tpautoaccept [on\|off\|toggle\|everyone\|friends\|nobody]` | — | `sunlight.ptp.command.autoaccept` | Set/toggle auto-accept mode. | Natively supports `everyone/friends/nobody`; also syncs with Settings module when enabled. |

## Permissions

| Permission | Description |
| --- | --- |
| `sunlight.ptp.command.root` | PTP root permission node |
| `sunlight.ptp.command.accept` | Accept requests/invites |
| `sunlight.ptp.command.decline` | Decline requests/invites |
| `sunlight.ptp.command.invite` | Send teleport invites (`/tpahere`) |
| `sunlight.ptp.command.request` | Send teleport requests (`/tpa`) |
| `sunlight.ptp.command.cancel` | Cancel outgoing requests |
| `sunlight.ptp.command.requests.list` | List pending requests |
| `sunlight.ptp.command.toggle` | Toggle PTP requests for self |
| `sunlight.ptp.command.toggle.others` | Toggle PTP requests for others |
| `sunlight.ptp.command.autoaccept` | Toggle/set auto-accept mode |
| `sunlight.ptp.bypass.requests.disabled` | Bypass target having requests disabled |
| `sunlight.ptp.bypass.cost` | Bypass send/accept teleport costs |
| `sunlight.ptp.bypass.cooldown` | Bypass request cooldown |
| `sunlight.ptp.bypass.safety` | Bypass PTP safety checks |

## Configuration

Source: `moduleImpl/ptp/config/PTPSettings.java`

| Key | Default | Description |
| --- | --- | --- |
| `Request_Timeout` | `60` | Request timeout in seconds. |
| `Cooldown.Request` | `15` | Cooldown after sending `/tpa` (seconds, `0` disables). |
| `Cooldown.Invite` | `15` | Cooldown after sending `/tpahere` (seconds, `0` disables). |
| `Teleport.Cost` | `0D` | Cost charged on accept to the teleported player (`0` disables). |
| `Cost.Request` | `0D` | Cost charged when sending `/tpa` (`0` disables). |
| `Cost.Invite` | `0D` | Cost charged when sending `/tpahere` (`0` disables). |
| `Request.Max_Incoming` | `0` | Max pending incoming requests per player (`0` disables). |
| `Request.Clear_Others_On_Accept` | `false` | Clear other pending incoming requests after accepting one. |
| `Request.Notify_On_Expire` | `true` | Notify sender/target when a request expires. |
| `Safety.Blocked_Worlds.From` | `[]` | Worlds where players cannot send/accept PTP teleports. |
| `Safety.Blocked_Worlds.To` | `[]` | Worlds blocked as PTP teleport origin/destination. |
| `Safety.Disallow_Cross_World` | `false` | Deny requests across different worlds. |
| `Safety.Deny_When_Dead` | `true` | Deny when teleported player is dead. |
| `Safety.Deny_When_In_Vehicle` | `false` | Deny when teleported player is in a vehicle. |
| `Safety.Deny_When_Falling` | `false` | Deny when teleported player is falling. |
| `Safety.Deny_When_Elytra` | `false` | Deny when teleported player is gliding. |
| `Safety.Deny_When_Burning` | `false` | Deny when teleported player is on fire. |
| `Safety.Combat_Window_Seconds` | `0` | Deny if teleported player took damage within this window (`0` disables). |
| `Safety.Min_Health` | `0D` | Minimum health required for teleported player (`0` disables). |

## Placeholder

* `%ptp_requests_enabled%`

## Behavior, compatibility, and integration notes

* Stores pending requests per target UUID and expires them based on timeout.
* Prevents sending a new request to the same player while an active one is pending.
* Applies separate cooldowns for `/tpa` and `/tpahere`.
* Supports send costs (`/tpa`, `/tpahere`) and accept cost (teleported player).
* Supports max incoming pending requests per target.
* Supports configurable safety checks (worlds, cross-world, dead/vehicle/falling/gliding/burning/combat window/min health).
* Supports accept/decline events and integrates with Settings module audience/auto-accept behavior where available.
* Auto-accept supports native modes (`everyone/friends/nobody`) and syncs with Settings module when enabled.
* Can optionally clear other pending requests on accept and notify on expiry.
* Requests are cleared on player quit.
* Costs/cooldowns/safety can be bypassed with permissions.

## Related documentation

- [Warmups module](../modules/warmups.md)
