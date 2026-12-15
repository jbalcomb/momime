# Spell trade choices always leave room to refuse

Patch: [`0001-diplomacy-trade-choices.patch`](0001-diplomacy-trade-choices.patch) (includes a PNG, so apply it with `git apply`)
Applies to: `momime` repo root (paths are `Client/...`). The test uses `UITestSupport` from the
[ui-golden-tests](../ui-golden-tests/README.md) patch.

## Report

> If a Wizard has four or more spells available to trade, you can't exit the trade conversation and back out of the deal
> once it has been initiated (not enough room for the "Nope" option). I've been robbed of Cracks Call by Merlin.

## Cause

The diplomacy text area (`frmDiplomacyText`) is 620x108. In the medium font that's room for 6 lines. The server offers up to
`MAXIMUM_TRADEABLE_SPELLS` = 4 spells. When the other wizard asks for one of our spells, the client shows:

- the question, which takes 1 or 2 lines depending on the spell's name,
- one line per spell,
- the refuse option last.

With a 2-line question that's 7 lines, so the refuse option is cut off, leaving no way to back out. With "Great
Unsummoning" as the requested spell, the question takes 2 lines.

## Fix

`DiplomacyUI.showText`: if the choices don't all fit one per line under the text, they're laid out across columns in
reading order, in a `GridLayout` panel as wide as the text area. With 4 spells, that's 2 rows of 3, with the refuse option
last. The number of columns comes from the space actually left, so longer text or translations still fit. Choices that
already fit stay one per line, exactly as before. This also covers any other state with many choices, such as offering
tribute.

## Tests

`TestDiplomacyUI.testDiplomacyUI_ExchangeSpellOurs_FourSpells` (new) opens the dialog with the other wizard asking for
Great Unsummoning and offering 4 spells, using the English wording.

- It compares the dialog with a golden image showing all 4 spells and "Refuse Ariel's proposal".
- It clicks where the image shows the refuse option and checks a `RequestDiplomacyMessage` with `REFUSE_EXCHANGE_SPELL`
  is sent.
- With the old `showText`, the image shows only the 4 spells and the test fails.

The test helper now takes the text state, the requested spell and the spell list, and the two existing tests pass the
original values.

The image and the click point are for your fonts. Our fork uses bigger fonts, so its copy of the test has its own image
and click point.
