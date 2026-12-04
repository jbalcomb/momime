package momime.client.ui;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseEvent;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Logs every mouse button press: which window and component it landed on, where, and whether that component listens for clicks.
 * Turned on by setting MOMIME_LOG_CLICKS, so players reporting that clicking something doesn't work can just send their client.log.
 */
public final class ClickLogger
{
	/** Class logger */
	private final static Log log = LogFactory.getLog (ClickLogger.class);

	/**
	 * Prevent instantiation
	 */
	private ClickLogger ()
	{
	}

	/**
	 * Starts logging mouse presses
	 */
	public final static void install ()
	{
		log.info ("Logging all mouse clicks");
		Toolkit.getDefaultToolkit ().addAWTEventListener ((e) ->
		{
			if ((e.getID () == MouseEvent.MOUSE_PRESSED) && (e instanceof MouseEvent me))
			{
				final Component c = me.getComponent ();
				final Window w = (c instanceof Window cw) ? cw : SwingUtilities.getWindowAncestor (c);
				final String windowTitle = (w instanceof Frame f) ? f.getTitle () : (w instanceof Dialog d) ? d.getTitle () : String.valueOf (w);

				String text = null;
				if (c instanceof JLabel l)
					text = l.getText ();
				else if (c instanceof AbstractButton b)
					text = b.getText ();

				log.info ("Mouse button " + me.getButton () + " pressed in window \"" + windowTitle + "\" on " + c.getClass ().getName () +
					(((text == null) || (text.isEmpty ())) ? "" : (" \"" + text + "\"")) +
					" at " + me.getX () + "," + me.getY () + " (screen " + me.getXOnScreen () + "," + me.getYOnScreen () + ")" +
					", listens for clicks: " + ((c.getMouseListeners ().length > 0) || (c instanceof AbstractButton)));
			}
		}, AWTEvent.MOUSE_EVENT_MASK);
	}
}
