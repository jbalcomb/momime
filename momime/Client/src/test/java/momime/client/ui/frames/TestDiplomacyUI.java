package momime.client.ui.frames;

import momime.common.messages.DiplomacyAction;
import momime.common.messages.clienttoserver.RequestDiplomacyMessage;
import com.ndg.multiplayer.base.client.ClientToServerConnection;
import java.awt.event.MouseEvent;
import java.awt.Point;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ndg.multiplayer.session.MultiplayerSessionUtils;
import com.ndg.multiplayer.session.PlayerPublicDetails;
import com.ndg.utils.random.RandomUtils;
import com.ndg.utils.swing.ModifiedImageCache;
import com.ndg.utils.swing.NdgUIUtils;
import com.ndg.utils.swing.NdgUIUtilsImpl;
import com.ndg.utils.swing.layoutmanagers.xmllayout.XmlLayoutContainerEx;

import momime.client.ui.UITestSupport;
import momime.client.ClientTestData;
import momime.client.MomClient;
import momime.client.graphics.database.GraphicsDatabaseEx;
import momime.client.language.LanguageChangeMaster;
import momime.client.language.database.LanguageDatabaseHolder;
import momime.client.language.database.MomLanguagesEx;
import momime.client.languages.database.DiplomacyScreen;
import momime.client.ui.dialogs.OverlandEnchantmentsUI;
import momime.client.ui.fonts.CreateFontsForTests;
import momime.client.utils.SpellClientUtilsImpl;
import momime.client.utils.TextUtilsImpl;
import momime.client.utils.WizardClientUtils;
import momime.common.database.AnimationEx;
import momime.common.database.AnimationFrame;
import momime.common.database.CommonDatabase;
import momime.common.database.CommonDatabaseConstants;
import momime.common.database.Language;
import momime.common.database.LanguageTextVariant;
import momime.common.database.ProductionTypeEx;
import momime.common.database.RelationScore;
import momime.common.database.Spell;
import momime.common.database.WizardEx;
import momime.common.database.WizardPersonality;
import momime.common.messages.DiplomacyWizardDetails;
import momime.common.messages.FogOfWarMemory;
import momime.common.messages.KnownWizardDetails;
import momime.common.messages.MomGeneralPublicKnowledge;
import momime.common.messages.MomPersistentPlayerPrivateKnowledge;
import momime.common.utils.KnownWizardUtils;

/**
 * Tests the DiplomacyUI class
 */
@ExtendWith(MockitoExtension.class)
public final class TestDiplomacyUI extends ClientTestData
{
	/** Spell names; the requested spell's name is long enough that the question takes 2 lines */
	private final static Map<String, String> SPELL_NAMES = Map.of ("SP001", "Great Unsummoning",
		"SP002", "Cracks Call", "SP003", "Earth to Mud", "SP004", "Wall of Stone", "SP005", "Ice Bolt");
	
	/** Where "Refuse Ariel's proposal" is drawn when choosing from 4 spells, from the golden image */
	private final static Point REFUSE_WITH_FOUR_SPELLS = new Point (320, 357);

	/**
	 * Tests the DiplomacyUI class
	 * @param anotherWizard True if custom photo; false for standard photo 
	 * @param textState What the conversation is showing
	 * @param requestSpellID Spell being asked for, if any
	 * @param tradeableSpellIDs Spells to choose from, if any
	 * @return The diplomacy screen, laid out but not displayed
	 * @throws Exception If there is a problem
	 */
	public final DiplomacyUI testDiplomacyUI (final boolean anotherWizard, final DiplomacyTextState textState, final String requestSpellID,
		final List<String> tradeableSpellIDs) throws Exception
	{
		// Set look and feel
		final NdgUIUtils utils = new NdgUIUtilsImpl ();
		utils.useNimbusLookAndFeel ();

		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);

		if (!anotherWizard)
		{
			final WizardEx wizard = new WizardEx ();
			wizard.setPortraitImageFile ("/momime.client.graphics/wizards/WZ12.png");
			wizard.setDiplomacyAnimation ("TALKING_ANIM");
			when (db.findWizard ("WZ12", "DiplomacyUI")).thenReturn (wizard);
		}
		
		final RelationScore relationScore = new RelationScore ();
		relationScore.setEyesLeftImage ("/momime.client.graphics/ui/diplomacy/eyes-left-08.png");
		relationScore.setEyesRightImage ("/momime.client.graphics/ui/diplomacy/eyes-right-08.png");
		when (db.findRelationScore ("RS05", "DiplomacyUI")).thenReturn (relationScore);
		
		final WizardPersonality personality = new WizardPersonality ();
		lenient ().when (db.getWizardPersonality ()).thenReturn (Arrays.asList (personality));		// Only used for the initial contact greeting
		
		final LanguageTextVariant phrase = new LanguageTextVariant ();
		personality.getInitialMeetingPhrase ().add (phrase);
		phrase.getTextVariant ().add (createLanguageText (Language.ENGLISH, "Greetings OUR_PLAYER_NAME, it is I, TALKING_PLAYER_NAME!"));
		
		// Mock entries from the graphics XML
		final AnimationEx fade = new AnimationEx ();
		fade.setAnimationSpeed (8);
		for (int n = 1; n <= 15; n++)
		{
			final AnimationFrame frame = new AnimationFrame ();
			frame.setImageFile ("/momime.client.graphics/ui/mirror/mirror-fade-frame" + ((n < 10) ? "0" : "") + n + ".png");
			fade.getFrame ().add (frame);
		}
		
		final GraphicsDatabaseEx gfx = mock (GraphicsDatabaseEx.class);
		when (gfx.findAnimation (OverlandEnchantmentsUI.MIRROR_ANIM, "DiplomacyUI")).thenReturn (fade);
		
		// Image sizes
		final ModifiedImageCache cache = mock (ModifiedImageCache.class);
		for (int n = 0; n < 2; n++)
		{
			final BufferedImage originalSize = utils.loadImage ((n == 0) ? relationScore.getEyesLeftImage () : relationScore.getEyesRightImage ());
			final Image doubleSize = originalSize.getScaledInstance (originalSize.getWidth () * 2, originalSize.getHeight () * 2, Image.SCALE_FAST);
			when (cache.doubleSize ((n == 0) ? relationScore.getEyesLeftImage () : relationScore.getEyesRightImage ())).thenReturn (doubleSize);
		}
		
		// Mock entries from the language XML
		final DiplomacyScreen diplomacyScreenLang = new DiplomacyScreen ();
		diplomacyScreenLang.getTitle ().add (createLanguageText (Language.ENGLISH, "Diplomacy"));
		diplomacyScreenLang.getRefuseProposal ().add (createLanguageText (Language.ENGLISH, "Refuse TALKING_PLAYER_NAME's proposal"));
		
		final LanguageTextVariant exchangeSpellOurs = new LanguageTextVariant ();
		exchangeSpellOurs.getTextVariant ().add (createLanguageText (Language.ENGLISH,
			"I am in great need of the spell of SPELL_NAME. Perhaps you would be willing to exchange it for another spell?"));
		diplomacyScreenLang.getExchangeSpellOursPhrase ().add (exchangeSpellOurs);
		
		// Spells being traded
		final List<String> spellIDs = new ArrayList<String> (tradeableSpellIDs);
		if (requestSpellID != null)
			spellIDs.add (requestSpellID);
		
		for (final String spellID : spellIDs)
		{
			final Spell spell = new Spell ();
			spell.getSpellName ().add (createLanguageText (Language.ENGLISH, SPELL_NAMES.get (spellID)));
			when (db.findSpell (spellID, "initializeText")).thenReturn (spell);
		}
		
		final MomLanguagesEx lang = mock (MomLanguagesEx.class);
		when (lang.getDiplomacyScreen ()).thenReturn (diplomacyScreenLang);
		
		final LanguageDatabaseHolder langHolder = new LanguageDatabaseHolder ();
		langHolder.setLanguages (lang);

		// Mock dummy language change master, since the language won't be changing
		final LanguageChangeMaster langMaster = mock (LanguageChangeMaster.class);
		
		// FOW (just to add the spell into)
		final FogOfWarMemory fow = new FogOfWarMemory ();
		
		final MomPersistentPlayerPrivateKnowledge priv = new MomPersistentPlayerPrivateKnowledge ();
		priv.setFogOfWarMemory (fow);
		
		// Wizard we're talking to
		final KnownWizardUtils knownWizardUtils = mock (KnownWizardUtils.class);
		
		if (!anotherWizard)
		{
			final DiplomacyWizardDetails wizardDetails1 = new DiplomacyWizardDetails ();
			wizardDetails1.setStandardPhotoID ("WZ12");
			when (knownWizardUtils.findKnownWizardDetails (eq (fow.getWizardDetails ()), eq (1), anyString ())).thenReturn (wizardDetails1);
			
			final AnimationEx talkingAnim = new AnimationEx ();
			for (int n = 1; n <= 25; n++)
			{
				String s = Integer.valueOf (n).toString ();
				while (s.length () < 2)
					s = "0" + s;
				
				final AnimationFrame frame = new AnimationFrame ();
				frame.setImageFile ("/momime.client.graphics/wizards/WZ12-diplomacy-frame-" + s + ".png");
				talkingAnim.getFrame ().add (frame);
			}
			when (db.findAnimation ("TALKING_ANIM", "DiplomacyUI")).thenReturn (talkingAnim);
		}
		else
		{
			final DiplomacyWizardDetails wizardDetails2 = new DiplomacyWizardDetails ();
			wizardDetails2.setCustomPhoto (Files.readAllBytes (Paths.get (getClass ().getResource ("/CustomWizardPhoto.png").toURI ())));
			when (knownWizardUtils.findKnownWizardDetails (eq (fow.getWizardDetails ()), eq (2), anyString ())).thenReturn (wizardDetails2);
		}

		// Our wizard
		final KnownWizardDetails ourWizardDetails = new KnownWizardDetails ();
		when (knownWizardUtils.findKnownWizardDetails (eq (fow.getWizardDetails ()), eq (3), anyString ())).thenReturn (ourWizardDetails);
		
		// Players
		final MultiplayerSessionUtils multiplayerSessionUtils = mock (MultiplayerSessionUtils.class);
		final WizardClientUtils wizardClientUtils = mock (WizardClientUtils.class);
		final List<PlayerPublicDetails> players = new ArrayList<PlayerPublicDetails> ();
		
		final PlayerPublicDetails talkingWizard = new PlayerPublicDetails (null, null, null);
		when (multiplayerSessionUtils.findPlayerWithID (eq (players), eq (anotherWizard ? 2 : 1), anyString ())).thenReturn (talkingWizard);
		when (wizardClientUtils.getPlayerName (talkingWizard)).thenReturn ("Ariel");

		final PlayerPublicDetails ourWizard = new PlayerPublicDetails (null, null, null);
		when (multiplayerSessionUtils.findPlayerWithID (eq (players), eq (3), anyString ())).thenReturn (ourWizard); 
		when (wizardClientUtils.getPlayerName (ourWizard)).thenReturn ("Bob");
		
		// Production types
		final ProductionTypeEx gold = new ProductionTypeEx ();
		gold.getProductionTypeDescription ().add (createLanguageText (Language.ENGLISH, "Gold"));
		when (db.findProductionType (CommonDatabaseConstants.PRODUCTION_TYPE_ID_GOLD, "regenerateGoldOfferText")).thenReturn (gold);
		
		// Year
		final MomGeneralPublicKnowledge gpk = new MomGeneralPublicKnowledge ();
		gpk.setTurnNumber (10);
		
		// Client
		final MomClient client = mock (MomClient.class);
		when (client.getOurPersistentPlayerPrivateKnowledge ()).thenReturn (priv);
		when (client.getClientDB ()).thenReturn (db);
		when (client.getPlayers ()).thenReturn (players);
		when (client.getOurPlayerID ()).thenReturn (3);
		when (client.getGeneralPublicKnowledge ()).thenReturn (gpk);
		
		// Layout
		final XmlLayoutContainerEx layout = (XmlLayoutContainerEx) createXmlLayoutUnmarshaller ().unmarshal (getClass ().getResource ("/momime.client.ui.frames/DiplomacyUI.xml"));
		layout.buildMaps ();
		
		// Set up form
		final DiplomacyUI diplomacy = new DiplomacyUI ();
		diplomacy.setDiplomacyLayout (layout);
		diplomacy.setUtils (utils);
		diplomacy.setModifiedImageCache (cache);
		diplomacy.setClient (client);
		diplomacy.setGraphicsDB (gfx);
		diplomacy.setMultiplayerSessionUtils (multiplayerSessionUtils);
		diplomacy.setMediumFont (CreateFontsForTests.getMediumFont ());
		diplomacy.setLanguageHolder (langHolder);
		diplomacy.setLanguageChangeMaster (langMaster);
		diplomacy.setKnownWizardUtils (knownWizardUtils);
		diplomacy.setWizardClientUtils (wizardClientUtils);
		diplomacy.setTalkingWizardID (anotherWizard ? 2 : 1);
		diplomacy.setVisibleRelationScoreID ("RS05");
		diplomacy.setSpellClientUtils (new SpellClientUtilsImpl ());
		diplomacy.setRandomUtils (mock (RandomUtils.class));
		diplomacy.setPortraitState (DiplomacyPortraitState.APPEARING);
		diplomacy.setTextState (textState);
		diplomacy.setRequestSpellID (requestSpellID);
		diplomacy.getTradeableSpellIDs ().addAll (tradeableSpellIDs);
		diplomacy.setTextUtils (new TextUtilsImpl ());
		
		// Display form
		diplomacy.initializeTalkingWizard ();
		UITestSupport.assertLooksRight (() -> { diplomacy.createFrame (); return diplomacy.getFrame (); });
		return diplomacy;
	}

	/**
	 * Tests the DiplomacyUI form using a standard photo
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDiplomacyUI_StandardPhoto () throws Exception
	{
		testDiplomacyUI (false, DiplomacyTextState.INITIAL_CONTACT, null, new ArrayList<String> ());
	}

	/**
	 * Tests the DiplomacyUI form using a custom photo
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDiplomacyUI_CustomPhoto () throws Exception
	{
		testDiplomacyUI (true, DiplomacyTextState.INITIAL_CONTACT, null, new ArrayList<String> ());
	}

	/**
	 * Tests the other wizard asking for one of our spells, offering the most spells it can (4) in exchange.
	 * There must still be room to refuse.
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testDiplomacyUI_ExchangeSpellOurs_FourSpells () throws Exception
	{
		final DiplomacyUI diplomacy = testDiplomacyUI (false, DiplomacyTextState.PROPOSE_EXCHANGE_SPELL_OURS, "SP001", Arrays.asList ("SP002", "SP003", "SP004", "SP005"));
		
		// Click where the golden image shows "Refuse Ariel's proposal"
		final ClientToServerConnection serverConnection = mock (ClientToServerConnection.class);
		when (diplomacy.getClient ().getServerConnection ()).thenReturn (serverConnection);
		
		// (No need to check the window still looks like the golden image - testDiplomacyUI just did, and the click point is in the text, which doesn't animate)
		UITestSupport.click (diplomacy.getFrame (), REFUSE_WITH_FOUR_SPELLS.x, REFUSE_WITH_FOUR_SPELLS.y, MouseEvent.BUTTON1);
		
		verify (serverConnection).sendMessageToServer (argThat ((m) -> (m instanceof RequestDiplomacyMessage msg) &&
			(msg.getAction () == DiplomacyAction.REFUSE_EXCHANGE_SPELL) && ("SP001".equals (msg.getRequestSpellID ()))));
	}
}