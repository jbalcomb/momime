package momime.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests the MomClientUiScale class
 */
public final class TestMomClientUiScale
{
	/**
	 * Tests the chooseScale method on common screen sizes, less a 48 pixel Windows 11 taskbar
	 */
	@Test
	public final void testChooseScale ()
	{
		// Too small to fit everything even at 1x, but never go below 1x
		assertEquals (1.0, MomClientUiScale.chooseScale (1024, 720, true));
		assertEquals (1.0, MomClientUiScale.chooseScale (1366, 720, true));

		// Quarter steps below 2x
		assertEquals (1.25, MomClientUiScale.chooseScale (1600, 852, true));
		assertEquals (1.5, MomClientUiScale.chooseScale (1920, 1032, true));
		assertEquals (1.75, MomClientUiScale.chooseScale (1920, 1200, true));

		// Whole numbers from 2x up
		assertEquals (2.0, MomClientUiScale.chooseScale (2560, 1392, true));
		assertEquals (3.0, MomClientUiScale.chooseScale (3840, 2112, true));

		// Exactly the size of the largest window at 2x
		assertEquals (2.0, MomClientUiScale.chooseScale (MomClientUiScale.LARGEST_WINDOW_WIDTH * 2, MomClientUiScale.LARGEST_WINDOW_HEIGHT * 2, true));
		assertEquals (1.75, MomClientUiScale.chooseScale (MomClientUiScale.LARGEST_WINDOW_WIDTH * 2 - 1, MomClientUiScale.LARGEST_WINDOW_HEIGHT * 2, true));

		// Without fractional scales (Linux), only whole numbers
		assertEquals (1.0, MomClientUiScale.chooseScale (1920, 1032, false));
		assertEquals (2.0, MomClientUiScale.chooseScale (2560, 1392, false));
		assertEquals (3.0, MomClientUiScale.chooseScale (3840, 2112, false));
		assertEquals (1.0, MomClientUiScale.chooseScale (800, 600, false));
	}
}
