# Scale the client UI to fit the screen, without breaking clicks

Patch: [`0001-ui-scale.patch`](0001-ui-scale.patch)
Applies to: `momime` repo root (paths are `Assembly/...`, `Client/...`).

## Background

On a 1920x1080 screen at 100% Windows scaling, the client is 640x480 in the middle of the screen, which is small.
Our fork's 1.7.1 release candidates tried to fix this, and broke the spellbook. This patch is the replacement. Against
your code, it only adds things; nothing of yours is changed except one log line and the client launchers.

## What went wrong in our release candidates (not in your code)

Our rc1 launchers forced `-Dsun.java2d.uiScale=2.0`, and any window that then didn't fit on the screen was wrapped in
a `JLayer` that shrank it and re-sent its mouse events. Two players reported, on 1920x1080 and smaller screens:

> Can't turn the pages nor swap to the bookmarks. I can just quite manage to cast one of the starting spells if I
> click about a centimeter below the spells' name

> it's like where you need to click is off in some places, but in the spelltome it's x3

We reproduced every part of this on a virtual 1920x1032 screen (1080p, less a Windows 11 taskbar) and on 1366x720:

- 2x leaves 960x516 for Java, so every 640x480 window, the overland map included, got wrapped.
- The layer marked each original mouse event as consumed, and Swing doesn't deliver those, so the window's own
  handler never ran. That's how `SpellBookNewUI` handles page corners, bookmarks and the close tab.
- The layer re-sent each event to the deepest component under the mouse. For a spell, that is the name label, which
  has no listener, so the click was lost. The description text under the name does have the spell's listener, which
  is why clicking about 1 cm below the name worked.

The same clicks all worked on the same build at scale 1. This patch removes all of that: `MomClientFrameUI` and the
server launchers are back to exactly your versions.

## The fix

### `MomClientUiScale` (new) and `MomClientKickOff`

Before anything else, the client picks the largest UI scale at which **every** window fits on the screen, less the
taskbar. The largest windows are `CitiesListUI` (1010 wide) and `WizardsUI` (672 tall).

- From 2x up, only whole numbers, so the pixel art stays sharp.
- Below 2x, quarter steps on Windows: 1920x1080 gets 1.5x. Linux Java only supports whole numbers, so there it's 1x.
- On macOS nothing changes, because the system scales for Retina displays itself and Java ignores the property.

| Usable screen (less taskbar) | Windows | Linux |
|---|---|---|
| 1366x720 | 1 | 1 |
| 1600x852 | 1.25 | 1 |
| 1920x1032 | 1.5 | 1 |
| 2560x1392 | 2 | 2 |
| 3840x2112 | 3 | 3 |

Java fixes the UI scale when its graphics start, and the screen can't be measured before that. So if the chosen scale
differs from the one Java started with, the client starts itself again in a new JVM with `-Dsun.java2d.uiScale` set
(same Java, JVM options, classpath and arguments) and the first JVM waits for it and exits with its exit code. The
restart costs about a second.

Setting `sun.java2d.uiScale` turns the automatic choice off. The launchers do this when `MOMIME_UI_SCALE` is set, so
players can still pick, e.g. `set MOMIME_UI_SCALE=1`.

### `ClickLogger` (new) and `MomClientImpl`

- The "Starting up UI" log line now includes the UI scale and why it was chosen.
- Setting `MOMIME_LOG_CLICKS=1` logs every mouse press: window, component, position, and whether that component
  listens for clicks. A player who reports "clicking X does nothing" can turn it on and send `client.log`.

### Launchers

`client.bat` / `client.sh` pass `-Dsun.java2d.uiScale` only when `MOMIME_UI_SCALE` is set.

## Tests

`TestMomClientUiScale.testChooseScale` covers the table above, the 1x minimum, and the exact 2x boundary.

In the real client, on virtual screens, using a Java agent (Linux) or the client's own click log (Windows) to find
components and the AWT Robot to click them. The Windows runs are the Windows build with its bundled Java 25, under
Wine. "Before" is our rc2, with the forced 2x and the scaling layer.

| Build | Screen | Scale | Spell name (right-click opens help) | Bookmark | Page corner | Close tab |
|---|---|---|---|---|---|---|
| Before, Linux | 1920x1032 | 2 forced, book shrunk 0.948 | nothing | nothing | nothing | nothing |
| Before, Linux | 1366x720 | 2 forced, book shrunk 0.637 | nothing | nothing | nothing | nothing |
| Before, Windows | 1920x1032 | 2 forced, book shrunk 0.948 | nothing | nothing | nothing | nothing |
| After, Linux | 1366x720 | 1 | works | works | works | works |
| After, Linux | 2560x1392 | 2 (restarted) | works | works | works | works |
| After, Windows | 1920x1032 | 1.5 (restarted) | works | works | works | works |

In every "before" run, right-clicking the description text under the spell name did open help, which is exactly the
"about a centimetre below the name" the players described.
