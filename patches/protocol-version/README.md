# Let different releases play together when their network protocol matches

Patch: [`0001-protocol-version.patch`](0001-protocol-version.patch)
Applies to: `momime` repo root (paths are `Common/...`, `Client/...`, `Server/...`).

## Before

The client and server start their network stream with the tag `MoMIME-<release version>`, from
`${momime.client.version}` / `${momime.server.version}`. Any two different releases refuse to connect, even when nothing
that goes between them has changed. The player sees "this server appears to be running MoMIME-1.7.1-rc2 instead of
MoMIME-1.7.1-rc3".

## What actually has to match

- **The database contents don't.** The server sends its database to clients as they join, in the general public
  knowledge, and the client uses that.
- **The message formats do, but less strictly than the tag says.** `MultipleUnmarshallStream` doesn't validate against
  the schemas, so an older version ignores an optional element added to an existing message. Removing or renaming
  things, changing their meaning, or adding new messages does break it.
- **The database schema**, for the same reasons, since the database goes over the network.
- **Shared calculations in `momime.common`, softly.** The client works out its own copy of things like city production
  to display them. A mismatch doesn't break the game, since the server's result is what counts, but the client would
  show players the wrong numbers.

## The change

- `Common/.../MomProtocolVersion.java` (new): `PROTOCOL_VERSION` (now 1) and `CONVERSATION_TAG = "MoMIME-protocol-" + PROTOCOL_VERSION`.
  Its class description says when to raise the number.
- `momime-client-beans.xml` and `momime-server-beans.xml`: `conversationTag` is `#{T(momime.common.MomProtocolVersion).CONVERSATION_TAG}`.
  The release version is still shown on the main menu as before.
- `Common/.../TestMomProtocolVersion.java` (new): fingerprints the message schemas, `MoMIMECommonDatabase.xsd` and
  `MoMIMEClientDatabase.xsd` with SHA-256 (ignoring line endings) and fails when they change. That's the reminder to
  decide whether to raise `PROTOCOL_VERSION`. Either way, you then paste the new fingerprint, which the failure message
  gives you, into the test.

Shared calculation changes can't be detected automatically, so they rely on the class description.

## Compatibility

The first release with this can't connect to older releases, because they still send the release version. After that,
releases with the same protocol number connect to each other, whatever their release versions.

## Tests

- `testWireSchemasReviewed` passes with the current schemas.
- `testConversationTag` checks the tag doesn't contain the release version.
- Checked in the real game: a client relabelled as a different release version connected to the server and joined a game.
