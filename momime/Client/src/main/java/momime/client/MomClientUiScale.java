package momime.client;

import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Picks how much to scale up the whole UI, so that it is as large as it can be while every window still fits on the screen.
 *
 * Java fixes the UI scale (the sun.java2d.uiScale property) when it first starts up its graphics, and we can't find out how big
 * the screen is without starting up the graphics.  So if the scale Java started with isn't the one we want, the client is
 * started again in a new JVM with the right scale, and this one just waits for it to finish.
 *
 * Setting sun.java2d.uiScale yourself (the launchers do this if MOMIME_UI_SCALE is set) turns this off.
 *
 * Like MomClientKickOff, this deliberately doesn't declare a log, because it runs before log4j is configured.
 */
public final class MomClientUiScale
{
	/** Java's own system property for the UI scale */
	public final static String UI_SCALE_PROPERTY = "sun.java2d.uiScale";

	/** System property set on the restarted client, recording why it picked the scale it did */
	public final static String UI_SCALE_CHOSEN_PROPERTY = "momime.uiScaleChosen";

	/** Width of the widest window the client shows, before scaling (CitiesListUI) */
	final static int LARGEST_WINDOW_WIDTH = 1010;

	/** Height of the tallest window the client shows, before scaling (WizardsUI) */
	final static int LARGEST_WINDOW_HEIGHT = 672;

	/**
	 * Prevent instantiation
	 */
	private MomClientUiScale ()
	{
	}

	/**
	 * Picks the scale.  From 2x upwards only whole numbers are used, so the pixel art stays sharp.  Below 2x, quarter steps are used if
	 * Java supports them (it only does on Windows), because otherwise a typical 1920x1080 screen would be stuck at 1x, which is too small to play comfortably.
	 *
	 * @param usableWidth Width of the screen in real device pixels, less any taskbar
	 * @param usableHeight Height of the screen in real device pixels, less any taskbar
	 * @param fractionalScalesSupported Whether Java can scale the UI by fractions on this platform
	 * @return Largest scale at which every window fits, never less than 1
	 */
	final static double chooseScale (final int usableWidth, final int usableHeight, final boolean fractionalScalesSupported)
	{
		final double fit = Math.min ((double) usableWidth / LARGEST_WINDOW_WIDTH, (double) usableHeight / LARGEST_WINDOW_HEIGHT);

		final double scale;
		if ((fit >= 2) || (!fractionalScalesSupported))
			scale = Math.max (1, Math.floor (fit));
		else
			scale = Math.max (1, Math.floor (fit * 4) / 4);

		return scale;
	}

	/**
	 * If the UI scale wasn't set explicitly, picks one to suit the screen and, if Java started with a different scale, restarts the client with it.
	 *
	 * @param mainClass The class whose main method should be run again in the restarted client
	 * @param args Command line arguments to pass on to the restarted client
	 * @return Exit code of the restarted client, or null if the client wasn't restarted, and so should carry on starting up as normal
	 * @throws Exception If there is a problem starting the restarted client
	 */
	final static Integer restartAtChosenScaleIfNeeded (final Class<?> mainClass, final String [] args) throws Exception
	{
		final Integer exitCode;
		// On Mac, the system handles scaling for high resolution displays itself and Java ignores sun.java2d.uiScale
		final String osName = System.getProperty ("os.name", "");
		if ((System.getProperty (UI_SCALE_PROPERTY) != null) || (System.getProperty (UI_SCALE_CHOSEN_PROPERTY) != null) || (GraphicsEnvironment.isHeadless ()) ||
			(osName.startsWith ("Mac")))
			exitCode = null;
		else
		{
			// Bounds and insets are in Java's scaled units, so multiply up by the scale Java started with to get real device pixels
			final GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment ().getDefaultScreenDevice ().getDefaultConfiguration ();
			final double startScale = gc.getDefaultTransform ().getScaleX ();
			final Rectangle bounds = gc.getBounds ();
			final Insets insets = Toolkit.getDefaultToolkit ().getScreenInsets (gc);

			final int usableWidth = (int) Math.round ((bounds.width - insets.left - insets.right) * startScale);
			final int usableHeight = (int) Math.round ((bounds.height - insets.top - insets.bottom) * startScale);
			final double chosenScale = chooseScale (usableWidth, usableHeight, osName.startsWith ("Windows"));

			final String reason = chosenScale + " for usable screen " + usableWidth + "x" + usableHeight + " (system scale " + startScale + ")";
			System.out.println ("UI scale: " + reason);

			if (Math.abs (chosenScale - startScale) < 0.01)
			{
				System.setProperty (UI_SCALE_CHOSEN_PROPERTY, reason);
				exitCode = null;
			}
			else
			{
				final List<String> command = new ArrayList<String> ();
				command.add (Path.of (System.getProperty ("java.home"), "bin", "java").toString ());
				command.addAll (ManagementFactory.getRuntimeMXBean ().getInputArguments ());
				command.add ("-D" + UI_SCALE_PROPERTY + "=" + chosenScale);
				command.add ("-D" + UI_SCALE_CHOSEN_PROPERTY + "=" + reason);
				command.add ("-classpath");
				command.add (System.getProperty ("java.class.path"));
				command.add (mainClass.getName ());
				command.addAll (List.of (args));

				exitCode = new ProcessBuilder (command).inheritIO ().start ().waitFor ();
			}
		}

		return exitCode;
	}
}
