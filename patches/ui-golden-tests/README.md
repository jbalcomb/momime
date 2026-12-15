# Test windows with golden images and synthetic clicks, without displaying them

Patch: [`0001-ui-golden-tests.patch`](0001-ui-golden-tests.patch) (includes binary PNGs, so apply it with `git apply`)
Applies to: `momime` repo root (paths are `Client/...`).

## Before

52 Client test classes built a window (or a panel, component or image) with mocked data, showed it on screen for 5 to
20 seconds and asserted nothing. They needed someone watching, they took about 10 minutes of the Client build, and
they couldn't catch the spellbook click bug in our 1.7.1 release candidates.

## After

The Client tests take about 25 seconds and check what each window looks like against an approved image. No window appears
on screen, except in the few tests below that have to display one, and those put it far off screen. The spellbook also has
click tests.

| | Before | After |
|---|---|---|
| Show-and-sleep tests | 104 checks, about 10 minutes | 0 |
| Golden images | none | 119 |
| Client test run | about 10 minutes | about 25 seconds |

`TestAnimationControllerImpl` still sleeps, deliberately: it checks that animation ticks arrive over time.

## The change

### `MomClientFrameUI.createFrame ()` and `MomClientDialogUI.createDialog ()` (new)

In each, the code that creates, lays out and positions the window is moved out of `setVisible` unchanged, and
`setVisible` calls it. Tests call it directly to get a laid-out window that isn't on screen.

### `UITestSupport` (new, test code)

- `assertLooksRight (create)`, used by almost every converted test, creates the window and paints it in one Swing
  event, so animation timers can't fire in between and every run sees the same first frame. It then compares the result with
  `src/test/resources/momime.client.ui.golden/<Class>.<testMethod>-<n>.png`. The name comes from the running test
  method, so tests that share a helper still get separate images.
- `assertLooksRightOnceLoaded` is the same, but keeps repainting until it stops changing, for windows that load things
  in the background, such as images in `HelpUI` text.
- `render (window, scale)` paints at any UI scale (the spellbook is checked at 1x, 1.5x and 2x), and `assertMatchesGolden`
  compares any image. The window is laid out (`validate`) first. Without that, a table filled in just before painting
  shows up empty.
- `assertMatchesGolden` allows small differences per pixel and a few differing pixels. If an image doesn't match, it
  writes the actual image and a diff image (differing pixels in red) to `target/golden-failures`.
- `click (window, x, y, button)` sends pressed, released and clicked events to the window itself. Swing routes them to
  whichever component is under the point, as it does for a real click, and the real mouse is never touched.
  `assertLooksLikeGolden` checks the window still matches the image the click points were taken from.
- `fixedRandom ()` returns a `RandomUtils` that gives the same numbers every run. `WizardsUI` and `NewGameUI` pick
  spell book images at random.

### Tests that have to display a window

They put it at (-10000, -10000):

- `TestHelpUI`, because `HelpUI.show…` methods call `setVisible (true)` themselves.
- `TestOverlandMapRightHandPanel`, which needs the panel displayed before some of its setup.
- `TestSpellBookNewUI.testCloseTab`, since something has to be visible to be closed.

### Test data changes, so images come out the same every run and on every machine

- `TestLoadGameUI`: fixed dates instead of `new GregorianCalendar ()`.
- `TestCombatUI`: the three combat terrain animation frames are now the same colour. `CombatUI` picks the frame from
  `System.nanoTime ()`, so no image could predict which one would be drawn.
- `Client/pom.xml`: surefire runs with `-Duser.language=en -Duser.country=GB -Duser.timezone=UTC`, since some windows draw
  dates. Checked by running the tests with the machine set to Tokyo time and German.

### Spellbook click tests (`TestSpellBookNewUI`)

| Test | Checks |
|---|---|
| `testAppearance` | Golden images at 1x, 1.5x and 2x |
| `testRightClickSpellName` | Right-clicking where "Unicorns" is drawn shows its help (`HelpUI.showSpellID`) |
| `testRightClickSpellDescription` | Same, on its description |
| `testBookmark` | Clicking the research bookmark turns to the research page |
| `testPageCorner` | Clicking the turned-up corner turns the page |
| `testCloseTab` | Clicking the red tab closes the book |

With our rc2 `MomClientFrameUI` (the scaling layer), run at `-Dsun.java2d.uiScale=2` on a 1920x1032 screen, all six fail.

## Platforms

Text antialiasing differs between operating systems, so images are only compared on Linux, the reference platform,
unless `-Dmomime.golden.compare=true`. On Windows and Mac the image checks are skipped and the click tests still run.

Java can't create windows when headless, so the tests need a display, as the old ones did. On a build server, use
`xvfb-run`.

## Approving images

Run with `-Dmomime.golden.update=true`, look at the images it writes, and commit them. All 119 in this patch were reviewed,
and the suite passed 3 times in a row, plus once in another time zone and language. Some windows show only the first
moment of an animation, e.g. `WizardWonUI` before the portrait fades in.

The images in this patch are drawn with your fonts (large 20, medium 15, small 10, tiny 11). Our fork uses bigger fonts,
so its own images differ; 107 of these were re-rendered from them on your fonts, and the whole suite passes on 1.7.0 with
this patch applied.
