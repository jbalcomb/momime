package momime.client.ui;

import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Component;
import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;
import javax.swing.RepaintManager;
import javax.swing.RootPaneContainer;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.ndg.utils.random.RandomUtils;

/**
 * Support for testing windows without displaying them or touching the real mouse and keyboard.
 *
 * - Windows are laid out (see MomClientFrameUI.createFrame and MomClientDialogUI.createDialog) but never shown.
 * - assertLooksRight creates a window, paints it and compares it with an approved "golden" image named after the test.
 *   render paints a window at any UI scale, for checking other scales or states with assertMatchesGolden.
 * - fixedRandom gives the same random numbers every run, for windows that pick things at random.
 * - click sends mouse events to a window as if the user clicked at a point in it.  The events go through Swing's normal routing
 *   to whichever component is under that point, exactly as a real click does.
 *
 * Golden images live in src/test/resources/momime.client.ui.golden.  Text antialiasing differs between operating systems, so the
 * images are only compared on Linux, the reference platform, unless -Dmomime.golden.compare=true.  To approve new or changed images,
 * run the tests with -Dmomime.golden.update=true, check the images it writes, and commit them.
 */
public final class UITestSupport
{
	/** Where golden images are kept, relative to the Client module */
	private final static String GOLDEN_DIR = "src/test/resources/momime.client.ui.golden";

	/** Where images from failed comparisons are written, relative to the Client module */
	private final static String FAILURES_DIR = "target/golden-failures";

	/** How much any one colour channel of a pixel may differ before the pixel counts as different */
	private final static int CHANNEL_TOLERANCE = 24;

	/** What fraction of pixels may differ before the images count as different */
	private final static double MAX_DIFFERENT_PIXELS = 0.002;

	/** How long to wait for animations to finish */
	private final static long ANIMATION_TIMEOUT_MILLIS = 10000;

	/**
	 * Prevent instantiation
	 */
	private UITestSupport ()
	{
	}

	/**
	 * @param action Code to run in the Swing thread, the way all Swing code should be run
	 * @throws Exception If the action throws an exception
	 */
	public final static void onSwingThread (final SwingAction action) throws Exception
	{
		final AtomicReference<Exception> thrown = new AtomicReference<Exception> ();
		try
		{
			EventQueue.invokeAndWait (() ->
			{
				try
				{
					action.run ();
				}
				catch (final Exception e)
				{
					thrown.set (e);
				}
			});
		}
		catch (final InvocationTargetException e)
		{
			throw new Exception (e.getCause ());
		}

		if (thrown.get () != null)
			throw thrown.get ();
	}

	/**
	 * @param window Window to paint, which must have been laid out but needn't be visible
	 * @param scale UI scale to paint at, e.g. 1.5 to see the window as it looks with -Dsun.java2d.uiScale=1.5
	 * @return Image of the window, transparent wherever the window is
	 * @throws Exception If there is a problem
	 */
	public final static BufferedImage render (final Window window, final double scale) throws Exception
	{
		final AtomicReference<BufferedImage> image = new AtomicReference<BufferedImage> ();
		onSwingThread (() -> image.set (paint (window, scale)));
		return image.get ();
	}

	/**
	 * The usual way to test what a window looks like: creates it and paints it in one go in the Swing thread, so that animation timers can't
	 * fire in between and every run sees the same first frame of any animation, then compares it with its golden image.
	 *
	 * The golden image is named after the test, as TestClass.testMethod-n.png without the "Test" prefix, where n counts the checks
	 * within that test.  So tests that share a helper method still each get their own image.
	 *
	 * @param create Creates and lays out the window without displaying it, e.g. () -> { ui.createFrame (); return ui.getFrame (); }
	 * @throws Exception If there is a problem
	 */
	public final static void assertLooksRight (final WindowCreator create) throws Exception
	{
		final String name = nameAfterTest ();
		final AtomicReference<BufferedImage> image = new AtomicReference<BufferedImage> ();
		onSwingThread (() -> image.set (paint (create.create (), 1)));
		assertMatchesGolden (image.get (), name);
	}

	/**
	 * Like assertLooksRight, but for windows that load something in the background, such as images in help text: keeps painting until
	 * two paints in a row match.  Don't use it for windows with continuous animations, which never stop changing.
	 *
	 * @param create Creates and lays out the window without displaying it
	 * @throws Exception If there is a problem
	 */
	public final static void assertLooksRightOnceLoaded (final WindowCreator create) throws Exception
	{
		final String name = nameAfterTest ();
		final AtomicReference<Window> window = new AtomicReference<Window> ();
		onSwingThread (() -> window.set (create.create ()));
		assertMatchesGolden (renderWhenStill (window.get (), 1), name);
	}

	/**
	 * @return Random number generator that gives the same numbers every run, for windows that pick things at random, like which spell book images to show
	 */
	public final static RandomUtils fixedRandom ()
	{
		final Random random = new Random (1);
		return new RandomUtils ()
		{
			@Override
			public final int nextInt (final int n)
			{
				return random.nextInt (n);
			}

			@Override
			public final boolean nextBoolean ()
			{
				return random.nextBoolean ();
			}

			@Override
			public final double nextDouble ()
			{
				return random.nextDouble ();
			}

			@Override
			public final double nextGaussian ()
			{
				return random.nextGaussian ();
			}
		};
	}

	/** How many golden images each test has checked so far */
	private final static Map<String, Integer> CHECKS_PER_TEST = new HashMap<String, Integer> ();

	/**
	 * @return Name for the next golden image of the JUnit test method that's running, as ClassWithoutTest.testMethod-n
	 */
	private final static String nameAfterTest ()
	{
		final String test = StackWalker.getInstance (StackWalker.Option.RETAIN_CLASS_REFERENCE).walk (frames -> frames.filter (f ->
		{
			try
			{
				return f.getDeclaringClass ().getDeclaredMethod (f.getMethodName ()).isAnnotationPresent (Test.class);
			}
			catch (final NoSuchMethodException e)
			{
				return false;
			}
		}).map (f -> f.getDeclaringClass ().getSimpleName ().replaceFirst ("^Test", "") + "." + f.getMethodName ()).findFirst ()).orElseThrow ();

		synchronized (CHECKS_PER_TEST)
		{
			final int n = CHECKS_PER_TEST.merge (test, 1, Integer::sum);
			return test + "-" + n;
		}
	}

	/**
	 * @param window Window to paint, which must have been laid out but needn't be visible; must be called in the Swing thread
	 * @param scale UI scale to paint at
	 * @return Image of the window
	 */
	private final static BufferedImage paint (final Window window, final double scale)
	{
		// Changes such as filling a table only lay the window out again later, so make sure that's happened before painting
		window.validate ();

		final Component root = (window instanceof RootPaneContainer rpc) ? rpc.getRootPane () : window;
		final BufferedImage img = new BufferedImage (Math.max (1, (int) Math.ceil (root.getWidth () * scale)), Math.max (1, (int) Math.ceil (root.getHeight () * scale)),
			BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics ();
		try
		{
			g.setRenderingHint (RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g.scale (scale, scale);

			// Paint straight into the image, rather than via Swing's back buffer for the screen
			final RepaintManager rm = RepaintManager.currentManager (root);
			final boolean doubleBuffered = rm.isDoubleBufferingEnabled ();
			rm.setDoubleBufferingEnabled (false);
			try
			{
				root.paint (g);
			}
			finally
			{
				rm.setDoubleBufferingEnabled (doubleBuffered);
			}
		}
		finally
		{
			g.dispose ();
		}
		return img;
	}

	/**
	 * Keeps painting the window until two paints in a row come out the same, so any animation (e.g. turning pages) has finished
	 *
	 * @param window Window to paint
	 * @param scale UI scale to paint at
	 * @return Image of the window once it stops changing
	 * @throws Exception If there is a problem, or the window is still changing after the timeout
	 */
	public final static BufferedImage renderWhenStill (final Window window, final double scale) throws Exception
	{
		final long timeout = System.currentTimeMillis () + ANIMATION_TIMEOUT_MILLIS;
		BufferedImage previous = render (window, scale);
		while (true)
		{
			Thread.sleep (250);
			final BufferedImage current = render (window, scale);
			if (countDifferentPixels (previous, current) == 0)
				return current;

			if (System.currentTimeMillis () > timeout)
				throw new Exception ("Window was still changing after " + ANIMATION_TIMEOUT_MILLIS + " ms");

			previous = current;
		}
	}

	/**
	 * @param expected One image
	 * @param actual Another image of the same size
	 * @return Number of pixels where any colour or alpha channel differs by more than the tolerance; -1 if the sizes differ
	 */
	public final static int countDifferentPixels (final BufferedImage expected, final BufferedImage actual)
	{
		if ((expected.getWidth () != actual.getWidth ()) || (expected.getHeight () != actual.getHeight ()))
			return -1;

		int count = 0;
		for (int y = 0; y < expected.getHeight (); y++)
			for (int x = 0; x < expected.getWidth (); x++)
			{
				final int e = expected.getRGB (x, y);
				final int a = actual.getRGB (x, y);
				if (e != a)
					for (int shift = 0; shift < 32; shift = shift + 8)
						if (Math.abs (((e >>> shift) & 0xFF) - ((a >>> shift) & 0xFF)) > CHANNEL_TOLERANCE)
						{
							count++;
							break;
						}
			}

		return count;
	}

	/**
	 * Checks an image against its approved golden image.
	 *
	 * @param actual Image to check
	 * @param name Name of the golden image, without the .png
	 * @throws IOException If there is a problem reading or writing images
	 */
	public final static void assertMatchesGolden (final BufferedImage actual, final String name) throws IOException
	{
		final File golden = new File (GOLDEN_DIR, name + ".png");
		if (Boolean.getBoolean ("momime.golden.update"))
		{
			golden.getParentFile ().mkdirs ();
			ImageIO.write (actual, "png", golden);
			return;
		}

		Assumptions.assumeTrue (Boolean.getBoolean ("momime.golden.compare") || System.getProperty ("os.name", "").startsWith ("Linux"),
			"Golden images are only compared on Linux, the reference platform");

		final File failures = new File (FAILURES_DIR);
		if (!golden.exists ())
		{
			failures.mkdirs ();
			ImageIO.write (actual, "png", new File (failures, name + "-actual.png"));
			fail ("No golden image " + golden + " - check " + failures + "/" + name + "-actual.png, and if it is right, approve it by running with -Dmomime.golden.update=true");
		}

		final BufferedImage expected = ImageIO.read (golden);
		final int different = countDifferentPixels (expected, actual);
		final int allowed = (int) (expected.getWidth () * expected.getHeight () * MAX_DIFFERENT_PIXELS);
		if ((different < 0) || (different > allowed))
		{
			failures.mkdirs ();
			ImageIO.write (actual, "png", new File (failures, name + "-actual.png"));
			if (different >= 0)
				ImageIO.write (diff (expected, actual), "png", new File (failures, name + "-diff.png"));

			fail (name + " doesn't match its golden image: " + ((different < 0) ? "image is " + actual.getWidth () + "x" + actual.getHeight () + " but golden is " +
				expected.getWidth () + "x" + expected.getHeight () : different + " pixels differ, " + allowed + " allowed") + ". See " + failures);
		}
	}

	/**
	 * For click tests, which click on points taken from a golden image: checks the window still looks like that image, so the points are
	 * still where things are drawn.  The size is checked everywhere; the pixels only where golden images are compared.
	 *
	 * @param window Window about to be clicked on
	 * @param name Name of the golden image the click points were taken from, without the .png
	 * @throws Exception If there is a problem
	 */
	public final static void assertLooksLikeGolden (final Window window, final String name) throws Exception
	{
		final BufferedImage actual = renderWhenStill (window, 1);
		final File golden = new File (GOLDEN_DIR, name + ".png");
		if (!golden.exists ())
			fail ("No golden image " + golden);

		final BufferedImage expected = ImageIO.read (golden);
		if ((expected.getWidth () != actual.getWidth ()) || (expected.getHeight () != actual.getHeight ()))
			fail ("Window is " + actual.getWidth () + "x" + actual.getHeight () + " but golden image " + name + " is " + expected.getWidth () + "x" + expected.getHeight ());

		if (Boolean.getBoolean ("momime.golden.compare") || System.getProperty ("os.name", "").startsWith ("Linux"))
			assertMatchesGolden (actual, name);
	}

	/**
	 * @param expected One image
	 * @param actual Another image of the same size
	 * @return Faded copy of the expected image, with the pixels that differ in red
	 */
	private final static BufferedImage diff (final BufferedImage expected, final BufferedImage actual)
	{
		final BufferedImage diff = new BufferedImage (expected.getWidth (), expected.getHeight (), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < expected.getHeight (); y++)
			for (int x = 0; x < expected.getWidth (); x++)
			{
				final int e = expected.getRGB (x, y);
				final int a = actual.getRGB (x, y);
				diff.setRGB (x, y, (e == a) ? ((e & 0x00FFFFFF) | 0x40000000) : 0xFFFF0000);
			}
		return diff;
	}

	/**
	 * Clicks a window at a point, the way a user would, without touching the real mouse.  The events go to the window itself
	 * and Swing routes them to whichever component is under the point, just like a real click.
	 *
	 * @param window Window to click in
	 * @param x X coordinate within the window, in unscaled pixels
	 * @param y Y coordinate within the window, in unscaled pixels
	 * @param button MouseEvent.BUTTON1 for the left button or MouseEvent.BUTTON3 for the right
	 * @throws Exception If there is a problem
	 */
	public final static void click (final Window window, final int x, final int y, final int button) throws Exception
	{
		final int downMask = (button == MouseEvent.BUTTON3) ? InputEvent.BUTTON3_DOWN_MASK : InputEvent.BUTTON1_DOWN_MASK;
		onSwingThread (() ->
		{
			final long now = System.currentTimeMillis ();
			window.dispatchEvent (new MouseEvent (window, MouseEvent.MOUSE_MOVED, now, 0, x, y, 0, false, MouseEvent.NOBUTTON));
			window.dispatchEvent (new MouseEvent (window, MouseEvent.MOUSE_PRESSED, now, downMask, x, y, 1, button == MouseEvent.BUTTON3, button));
			window.dispatchEvent (new MouseEvent (window, MouseEvent.MOUSE_RELEASED, now, 0, x, y, 1, false, button));
			window.dispatchEvent (new MouseEvent (window, MouseEvent.MOUSE_CLICKED, now, 0, x, y, 1, false, button));
		});
	}

	/**
	 * Creates a window to test, without displaying it
	 */
	@FunctionalInterface
	public interface WindowCreator
	{
		/**
		 * @return Window, laid out but not displayed
		 * @throws Exception If there is a problem
		 */
		public Window create () throws Exception;
	}

	/**
	 * Code to run in the Swing thread
	 */
	@FunctionalInterface
	public interface SwingAction
	{
		/**
		 * @throws Exception If there is a problem
		 */
		public void run () throws Exception;
	}
}
