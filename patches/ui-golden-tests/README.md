# Test windows with golden images and synthetic clicks, without displaying them

Patch: [`0001-ui-golden-tests.patch`](0001-ui-golden-tests.patch) (includes binary PNGs, so apply it with `git apply`)
Applies to: `momime` repo root (paths are `Client/...`).

## Before

Each of the 29 window tests in `Client/src/test/java/momime/client/ui/frames` builds its window with mocked data, shows it for
5 seconds and asserts nothing. They need someone watching, they take most of the Client build's time, and they
couldn't catch the spellbook click bug in our 1.7.1 release candidates.

## The change

This converts `TestSpellBookNewUI` as a pilot, plus the reusable parts.

### `MomClientFrameUI.createFrame ()` (new)

The code that creates, lays out and positions the frame is moved out of `setVisible` unchanged, and `setVisible` calls it.
Tests call it directly to get a laid-out window that isn't on screen.

### `UITestSupport` (new, test code)

- `render (window, scale)` paints a laid-out window into an image at any UI scale, e.g. 1.5 to see it as it looks with
  `-Dsun.java2d.uiScale=1.5`. `renderWhenStill` repaints until two paints match, so animations such as turning pages
  have finished.
- `assertMatchesGolden (image, name)` compares with an approved PNG in `src/test/resources/momime.client.ui.golden`. It
  allows small differences per pixel and a few differing pixels. If an image doesn't match, it writes the actual image and a diff image (differing pixels
  in red) to `target/golden-failures`.
- `click (window, x, y, button)` sends pressed, released and clicked events to the window itself. Swing routes them to
  whichever component is under the point, as it does for a real click, and the real mouse is never touched.
- `assertLooksLikeGolden (window, name)` is for click tests: it checks the window still looks like the image the click
  points were taken from, so the points are still where things are drawn. The size is always checked.

Text antialiasing differs between operating systems, so pixels are only compared on Linux, the reference platform,
unless `-Dmomime.golden.compare=true`. Everywhere else, the image tests are skipped and the click tests still run.
To approve new or changed images, run with `-Dmomime.golden.update=true`, look at the images it writes, and commit them.

### `TestSpellBookNewUI`

| Test | Checks |
|---|---|
| `testAppearance` | Golden images at 1x, 1.5x and 2x |
| `testRightClickSpellName` | Right-clicking where "Unicorns" is drawn shows its help (`HelpUI.showSpellID`) |
| `testRightClickSpellDescription` | Same, on its description |
| `testBookmark` | Clicking the research bookmark turns to the research page (golden image after the animation) |
| `testPageCorner` | Clicking the turned-up corner turns the page (golden image) |
| `testCloseTab` | Clicking the red tab closes the book. Something has to be visible to be closed, so this is the one test that shows the window, far off screen. |

All six run in about 6 seconds.

## Does it catch the real bug?

Yes. With our rc2 `MomClientFrameUI` (the scaling layer), run at `-Dsun.java2d.uiScale=2` on a 1920x1032 screen, all
six tests fail because the window is shrunk to 541x476. With the fix, all six pass.

## Needs

A display, as the existing window tests already did, because Java can't create windows when headless. On a build
server, run under `xvfb-run`. On a desktop, nothing appears except the close tab test's window, which is off screen.
