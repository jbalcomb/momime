package momime.common;

/**
 * Which clients and servers can play together.  They can if, and only if, they have the same protocol version.
 *
 * The client and server each start their network stream with CONVERSATION_TAG, and a mismatch is reported to the player as
 * "this server appears to be running ... instead of ...".  It is deliberately separate from the release version, so a release that
 * only changes the client (or only the server) can still play with the previous release.
 *
 * Raise PROTOCOL_VERSION when a release can't play with the previous one, which is when:
 * <ul>
 * <li>A message, or anything in one, is removed, renamed or changes meaning, or a new message is added (an older client or server
 *     wouldn't know what to do with it).  Adding an optional element to an existing message is fine, since older versions ignore it.</li>
 * <li>The common database schema changes in the same ways, because the server sends its database to clients as they join.
 *     The database's contents never need to match; the client always uses the server's.</li>
 * <li>Shared calculations in momime.common change in a way players would see, e.g. a production or combat calculation.
 *     The server's result is always the one that counts, but the client works out its own copy to display, so they would disagree.</li>
 * </ul>
 *
 * TestMomProtocolVersion fails when the message or database schemas change, as a reminder to decide whether to raise it.
 */
public final class MomProtocolVersion
{
	/** Raise this when a release can't play with the previous release; see class description */
	public final static int PROTOCOL_VERSION = 1;

	/** Tag the client and server start their network stream with */
	public final static String CONVERSATION_TAG = "MoMIME-protocol-" + PROTOCOL_VERSION;

	/**
	 * Prevent instantiation
	 */
	private MomProtocolVersion ()
	{
	}
}
