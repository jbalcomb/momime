package momime.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;

/**
 * Tests the MomProtocolVersion class
 */
public final class TestMomProtocolVersion
{
	/** Schemas that define what goes between client and server: the messages, and the databases the server sends */
	private final static String [] WIRE_SCHEMAS =
	{
		"/momime.common.messages/MoMIMEMessages.xsd",
		"/momime.common.messages/MoMIMEClientToServerMessages.xsd",
		"/momime.common.messages/MoMIMEServerToClientMessages.xsd",
		"/momime.common.database/MoMIMECommonDatabase.xsd",
		"/momime.client.database/MoMIMEClientDatabase.xsd"
	};

	/**
	 * Fingerprint of WIRE_SCHEMAS when PROTOCOL_VERSION was last reviewed.
	 *
	 * If this test fails, a schema that defines what goes between client and server has changed.  Read the class description of
	 * MomProtocolVersion and decide whether the change means this release can't play with the previous one.  If it does,
	 * raise PROTOCOL_VERSION.  Either way, update this to the new fingerprint the test reports.
	 */
	private final static String REVIEWED_FINGERPRINT = "5673311e9c56e39ec005499adf3e65a0711c4312c2d1978bcda4c487cda88429";

	/**
	 * Fails when the wire schemas change, as a reminder to decide whether to raise PROTOCOL_VERSION
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testWireSchemasReviewed () throws Exception
	{
		final MessageDigest digest = MessageDigest.getInstance ("SHA-256");
		for (final String schema : WIRE_SCHEMAS)
			try (final InputStream in = getClass ().getResourceAsStream (schema))
			{
				assertNotNull (in, "Couldn't find " + schema);

				// Ignore line endings, so the fingerprint is the same whether files were checked out on Windows or Linux
				final String text = new String (in.readAllBytes (), StandardCharsets.UTF_8).replace ("\r\n", "\n");
				digest.update (schema.getBytes (StandardCharsets.UTF_8));
				digest.update (text.getBytes (StandardCharsets.UTF_8));
			}

		final String fingerprint = HexFormat.of ().formatHex (digest.digest ());
		assertEquals (REVIEWED_FINGERPRINT, fingerprint, "A schema defining what goes between client and server has changed. " +
			"Decide whether MomProtocolVersion.PROTOCOL_VERSION needs raising (see its class description), then set REVIEWED_FINGERPRINT to " + fingerprint);
	}

	/**
	 * The conversation tag must not contain the release version, or every release would be incompatible with every other
	 */
	@Test
	public final void testConversationTag ()
	{
		assertEquals ("MoMIME-protocol-" + MomProtocolVersion.PROTOCOL_VERSION, MomProtocolVersion.CONVERSATION_TAG);
	}
}
