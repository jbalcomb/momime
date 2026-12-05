package momime.client.ui.frames;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JFrame;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.ndg.multiplayer.session.MultiplayerSessionUtils;
import com.ndg.multiplayer.session.PlayerPublicDetails;
import com.ndg.utils.swing.NdgUIUtils;
import com.ndg.utils.swing.NdgUIUtilsImpl;
import com.ndg.utils.swing.layoutmanagers.xmllayout.XmlLayoutContainerEx;

import momime.client.ClientTestData;
import momime.client.MomClient;
import momime.client.audio.MomAudioPlayer;
import momime.client.config.MomImeClientConfig;
import momime.client.config.SpellBookViewMode;
import momime.client.graphics.database.GraphicsDatabaseEx;
import momime.client.language.LanguageChangeMaster;
import momime.client.language.database.LanguageDatabaseHolder;
import momime.client.language.database.MomLanguagesEx;
import momime.client.languages.database.SpellBookScreen;
import momime.client.ui.UITestSupport;
import momime.client.ui.fonts.CreateFontsForTests;
import momime.client.utils.SpellBookPage;
import momime.client.utils.SpellClientUtils;
import momime.client.utils.TextUtilsImpl;
import momime.common.database.CommonDatabase;
import momime.common.database.CommonDatabaseConstants;
import momime.common.database.Language;
import momime.common.database.Pick;
import momime.common.database.ProductionTypeEx;
import momime.common.database.Spell;
import momime.common.database.SpellBookSection;
import momime.common.database.SpellBookSectionID;
import momime.common.database.SpellSetting;
import momime.common.messages.FogOfWarMemory;
import momime.common.messages.KnownWizardDetails;
import momime.common.messages.MomPersistentPlayerPrivateKnowledge;
import momime.common.messages.MomSessionDescription;
import momime.common.messages.SpellResearchStatus;
import momime.common.messages.SpellResearchStatusID;
import momime.common.messages.WizardState;
import momime.common.utils.KnownWizardUtils;
import momime.common.utils.SpellCastType;
import momime.common.utils.SpellUtils;

/**
 * Tests the SpellBookNewUI class, without displaying it: what it looks like at different UI scales, compared against approved
 * golden images, and that clicking on what's drawn does what it should.
 *
 * The mocks are lenient because each test only uses some of them.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public final class TestSpellBookNewUI extends ClientTestData
{
	/** Golden image the click points below were taken from */
	private final static String CLICK_POINTS_GOLDEN = "SpellBookNewUI-1.0x";

	/** Where the name "Unicorns" is drawn, in the window's coordinates, from the golden image */
	private final static Point UNICORNS_NAME = new Point (45, 287);

	/** Where the first line of the Unicorns description is drawn, from the golden image */
	private final static Point UNICORNS_DESCRIPTION = new Point (100, 302);

	/** Where the bookmark tab for the research section is drawn, from the golden image */
	private final static Point RESEARCH_BOOKMARK = new Point (493, 452);

	/** Where the turned-up corner of the right page is drawn, from the golden image */
	private final static Point RIGHT_PAGE_CORNER = new Point (520, 150);

	/** Where the red tab that closes the book is drawn, from the golden image */
	private final static Point CLOSE_TAB = new Point (503, 490);

	/** Help screen, to check which spell's help was asked for */
	private HelpUI helpUI;

	/** Our player, as the help screen needs it */
	private PlayerPublicDetails ourPlayer;

	/**
	 * @return Spellbook with three sections, laid out but not displayed
	 * @throws Exception If there is a problem
	 */
	private final SpellBookNewUI createSpellBook () throws Exception
	{
		// Set look and feel
		final NdgUIUtils utils = new NdgUIUtilsImpl ();
		utils.useNimbusLookAndFeel ();

		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);
		
		final List<SpellBookSection> sections = new ArrayList<SpellBookSection> ();
		int sectionNumber = 0;
		for (final String sectionName : new String [] {"Summoning spells", "Overland enchantments", "Research spells"})
		{
			sectionNumber++;

			final SpellBookSection section = new SpellBookSection ();
			section.setSpellBookSectionID (SpellBookSectionID.fromValue ((sectionNumber > 2) ? "SC98" : ("SC0" + sectionNumber)));
			section.getSpellBookSectionName ().add (createLanguageText (Language.ENGLISH, sectionName));
			section.setTabImageFile ("/momime.client.graphics/ui/spellBook/tab-" + section.getSpellBookSectionID ().value () + ".png");
			
			section.setTopperImageFile ((sectionNumber == 2) ? "/momime.client.graphics/ui/spellBook/tab-purple.png" : "/momime.client.graphics/ui/spellBook/tab-brown.png");
			
			if (sectionNumber > 2)
				when (db.findSpellBookSection (section.getSpellBookSectionID (), "SpellBookUI")).thenReturn (section);
			else
				when (db.findSpellBookSection (section.getSpellBookSectionID (), "SpellBookUI")).thenReturn (section);
			
			sections.add (section);
		}
		when (db.getSpellBookSection ()).thenReturn (sections);
		
		final ProductionTypeEx research = new ProductionTypeEx ();
		research.getProductionTypeSuffix ().add (createLanguageText (Language.ENGLISH, "RP"));
		when (db.findProductionType (CommonDatabaseConstants.PRODUCTION_TYPE_ID_RESEARCH, "SpellBookUI")).thenReturn (research);
		
		final ProductionTypeEx mana = new ProductionTypeEx ();
		mana.getProductionTypeSuffix ().add (createLanguageText (Language.ENGLISH, "MP"));
		when (db.findProductionType (CommonDatabaseConstants.PRODUCTION_TYPE_ID_MANA, "SpellBookUI")).thenReturn (mana);
		
		final Pick lifeSpells = new Pick ();
		lifeSpells.setPickBookshelfTitleColour ("FFFFFF");
		when (db.findPick ("MB01", "languageOrPageChanged")).thenReturn (lifeSpells);
		
		final Pick pinkSpells = new Pick ();
		pinkSpells.setPickBookshelfTitleColour ("EF75C8");
		when (db.findPick ("MB02", "languageOrPageChanged")).thenReturn (pinkSpells);
		
		// Mock entries from the language XML
		final SpellBookScreen spellBookScreenLang = new SpellBookScreen ();
		spellBookScreenLang.getTitle ().add (createLanguageText (Language.ENGLISH, "Spells"));
		
		final MomLanguagesEx lang = mock (MomLanguagesEx.class);
		when (lang.getSpellBookScreen ()).thenReturn (spellBookScreenLang);
		
		final LanguageDatabaseHolder langHolder = new LanguageDatabaseHolder ();
		langHolder.setLanguages (lang);

		// Mock dummy language change master, since the language won't be changing
		final LanguageChangeMaster langMaster = mock (LanguageChangeMaster.class);

		// Session description
		final SpellSetting spellSettings = new SpellSetting ();
		final MomSessionDescription sd = new MomSessionDescription ();
		sd.setSpellSetting (spellSettings);
		
		// Wizard
		final FogOfWarMemory mem = new FogOfWarMemory ();

		final KnownWizardDetails ourWizard = new KnownWizardDetails ();
		ourWizard.setWizardState (WizardState.ACTIVE);

		final KnownWizardUtils knownWizardUtils = mock (KnownWizardUtils.class);
		when (knownWizardUtils.findKnownWizardDetails (mem.getWizardDetails (), 2, "languageOrPageChanged")).thenReturn (ourWizard);
		
		final MomPersistentPlayerPrivateKnowledge priv = new MomPersistentPlayerPrivateKnowledge ();
		priv.setFogOfWarMemory (mem);
		
		// Some example spells
		final SpellUtils spellUtils = mock (SpellUtils.class);
		
		final Spell magicSpirit = new Spell ();
		magicSpirit.setSpellID ("SP201");
		magicSpirit.getSpellName ().add (createLanguageText (Language.ENGLISH, "Magic Spirit"));
		magicSpirit.getSpellDescription ().add (createLanguageText (Language.ENGLISH, "Summons magic spirit to meld with nodes and generate magic power."));
		magicSpirit.setOverlandCastingCost (30);
		when (spellUtils.spellCanBeCastIn (magicSpirit, SpellCastType.OVERLAND)).thenReturn (true);
		when (spellUtils.getModifiedOverlandCastingCost (magicSpirit, null, null, ourWizard.getPick (), mem.getMaintainedSpell (), spellSettings, db)).thenReturn (30);
		
		final Spell unicorns = new Spell ();
		unicorns.setSpellID ("SP136");
		unicorns.setSpellRealm ("MB01");
		unicorns.getSpellName ().add (createLanguageText (Language.ENGLISH, "Unicorns"));
		unicorns.getSpellDescription ().add (createLanguageText (Language.ENGLISH, "Summons a herd of unicorns. These lovely creatures can teleport to any square on the battlefield."));
		unicorns.setOverlandCastingCost (250);
		when (spellUtils.spellCanBeCastIn (unicorns, SpellCastType.OVERLAND)).thenReturn (true);
		when (spellUtils.getModifiedOverlandCastingCost (unicorns, null, null, ourWizard.getPick (), mem.getMaintainedSpell (), spellSettings, db)).thenReturn (225);

		final Spell foo = new Spell ();
		foo.setSpellID ("SP250");
		foo.setSpellRealm ("MB02");
		foo.getSpellName ().add (createLanguageText (Language.ENGLISH, "Foo"));
		foo.getSpellDescription ().add (createLanguageText (Language.ENGLISH, "Isn't it amazing having an overland enchantment that can be cast in combat!"));
		foo.setOverlandCastingCost (80);
		foo.setCombatCastingCost (25);
		when (spellUtils.spellCanBeCastIn (foo, SpellCastType.OVERLAND)).thenReturn (true);
		when (spellUtils.getModifiedOverlandCastingCost (foo, null, null, ourWizard.getPick (), mem.getMaintainedSpell (), spellSettings, db)).thenReturn (70);
		when (spellUtils.getModifiedCombatCastingCost (foo, null, true, ourWizard.getPick (), mem.getMaintainedSpell (), spellSettings, db)).thenReturn (20);
		
		final Spell mastery = new Spell ();
		mastery.setSpellID ("SP213");
		mastery.getSpellName ().add (createLanguageText (Language.ENGLISH, "Spell of Mastery"));
		mastery.getSpellDescription ().add (createLanguageText (Language.ENGLISH, "Banishes all opponent wizards to Limbo. You win."));
		mastery.setOverlandCastingCost (5000);
		mastery.setResearchCost (60000);
		
		final SpellResearchStatus researchStatus = new SpellResearchStatus ();
		researchStatus.setRemainingResearchCost (59000);
		researchStatus.setStatus (SpellResearchStatusID.RESEARCHABLE_NOW);
		researchStatus.setSpellID ("SP213");
		when (spellUtils.findSpellResearchStatus (priv.getSpellResearchStatus (), "SP213")).thenReturn (researchStatus);
		
		// Mock which sections and spells are on which pages
		final SpellBookPage summoningPage = new SpellBookPage ();
		summoningPage.setSectionID (SpellBookSectionID.SUMMONING);
		summoningPage.setFirstPageOfSection (true);
		summoningPage.getSpells ().add (magicSpirit);
		summoningPage.getSpells ().add (unicorns);

		final SpellBookPage overlandEnchantmentsPage = new SpellBookPage ();
		overlandEnchantmentsPage.setSectionID (SpellBookSectionID.OVERLAND_ENCHANTMENTS);
		overlandEnchantmentsPage.setFirstPageOfSection (true);
		overlandEnchantmentsPage.getSpells ().add (foo);
		
		final SpellBookPage researchPage = new SpellBookPage ();
		researchPage.setSectionID (SpellBookSectionID.RESEARCHABLE_NOW);
		researchPage.setFirstPageOfSection (true);
		researchPage.getSpells ().add (mastery);
		
		final SpellClientUtils spellClientUtils = mock (SpellClientUtils.class);
		when (spellClientUtils.generateSpellBookPages (any (SpellBookViewMode.class), any (SpellCastType.class))).thenReturn
			(Arrays.asList (summoningPage, overlandEnchantmentsPage, researchPage));
		
		when (spellClientUtils.getSpellsPerPage (SpellBookViewMode.STANDARD)).thenReturn (4);
		when (spellClientUtils.getSpellsPerPage (SpellBookViewMode.COMPACT)).thenReturn (11);
		
		// Mock client
		final MomClient client = mock (MomClient.class);
		when (client.getClientDB ()).thenReturn (db);
		when (client.getOurPersistentPlayerPrivateKnowledge ()).thenReturn (priv);
		when (client.getOurPlayerID ()).thenReturn (2);
		when (client.getSessionDescription ()).thenReturn (sd);
		
		// Client config
		final MomImeClientConfig config = new MomImeClientConfig ();
		config.setSpellBookViewMode (SpellBookViewMode.STANDARD);

		// Layout
		final XmlLayoutContainerEx bookLayout = (XmlLayoutContainerEx) createXmlLayoutUnmarshaller ().unmarshal (getClass ().getResource ("/momime.client.ui.frames/SpellBookUI.xml"));
		final XmlLayoutContainerEx spellLayout = (XmlLayoutContainerEx) createXmlLayoutUnmarshaller ().unmarshal (getClass ().getResource ("/momime.client.ui.frames/SpellBookUI-Spell.xml"));
		final XmlLayoutContainerEx compactLayout = (XmlLayoutContainerEx) createXmlLayoutUnmarshaller ().unmarshal (getClass ().getResource ("/momime.client.ui.frames/SpellBookUI-Compact.xml"));
		bookLayout.buildMaps ();
		spellLayout.buildMaps ();
		compactLayout.buildMaps ();
		
		// Set up form
		final SpellBookNewUI book = new SpellBookNewUI ();
		book.setSpellBookLayout (bookLayout);
		book.setSpellLayout (spellLayout);
		book.setCompactLayout (compactLayout);
		book.setClientConfig (config);
		book.setUtils (utils);
		book.setLanguageHolder (langHolder);
		book.setClient (client);
		book.setSpellUtils (spellUtils);
		book.setLanguageChangeMaster (langMaster);
		book.setKnownWizardUtils (knownWizardUtils);
		book.setTextUtils (new TextUtilsImpl ());
		book.setLargeFont (CreateFontsForTests.getLargeFont ());
		book.setMediumFont (CreateFontsForTests.getMediumFont ());
		book.setSmallFont (CreateFontsForTests.getSmallFont ());
		book.setCombatUI (new CombatUI ());
		book.setSpellClientUtils (spellClientUtils);
		book.setGraphicsDB (mock (GraphicsDatabaseEx.class));
		book.setSoundPlayer (mock (MomAudioPlayer.class));
		book.setCastType (SpellCastType.OVERLAND);


		// Right clicking a spell shows help about it
		helpUI = mock (HelpUI.class);
		ourPlayer = new PlayerPublicDetails (null, null, null);
		final MultiplayerSessionUtils multiplayerSessionUtils = mock (MultiplayerSessionUtils.class);
		when (multiplayerSessionUtils.findPlayerWithID (client.getPlayers (), 2, "clickSpell")).thenReturn (ourPlayer);
		book.setHelpUI (helpUI);
		book.setMultiplayerSessionUtils (multiplayerSessionUtils);

		// Lay out the window, without displaying it
		UITestSupport.onSwingThread (() -> book.createFrame ());
		return book;
	}

	/**
	 * Checks how the spellbook looks at 1x, and at the 1.5x and 2x UI scales the client picks for common screens
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testAppearance () throws Exception
	{
		final SpellBookNewUI book = createSpellBook ();
		for (final double scale : new double [] {1, 1.5, 2})
			UITestSupport.assertMatchesGolden (UITestSupport.renderWhenStill (book.getFrame (), scale), "SpellBookNewUI-" + scale + "x");
	}

	/**
	 * Right clicking on a spell's name shows help about that spell
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testRightClickSpellName () throws Exception
	{
		final SpellBookNewUI book = createSpellBook ();
		UITestSupport.assertLooksLikeGolden (book.getFrame (), CLICK_POINTS_GOLDEN);
		UITestSupport.click (book.getFrame (), UNICORNS_NAME.x, UNICORNS_NAME.y, MouseEvent.BUTTON3);

		verify (helpUI).showSpellID ("SP136", ourPlayer);
	}

	/**
	 * Right clicking on a spell's description also shows help about that spell
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testRightClickSpellDescription () throws Exception
	{
		final SpellBookNewUI book = createSpellBook ();
		UITestSupport.assertLooksLikeGolden (book.getFrame (), CLICK_POINTS_GOLDEN);
		UITestSupport.click (book.getFrame (), UNICORNS_DESCRIPTION.x, UNICORNS_DESCRIPTION.y, MouseEvent.BUTTON3);

		verify (helpUI).showSpellID ("SP136", ourPlayer);
	}

	/**
	 * Clicking a section's bookmark turns to that section
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testBookmark () throws Exception
	{
		final SpellBookNewUI book = createSpellBook ();
		UITestSupport.assertLooksLikeGolden (book.getFrame (), CLICK_POINTS_GOLDEN);
		UITestSupport.click (book.getFrame (), RESEARCH_BOOKMARK.x, RESEARCH_BOOKMARK.y, MouseEvent.BUTTON1);
		UITestSupport.assertMatchesGolden (UITestSupport.renderWhenStill (book.getFrame (), 1), "SpellBookNewUI-afterBookmark");
	}

	/**
	 * Clicking the turned-up corner of the right page turns the page
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testPageCorner () throws Exception
	{
		final SpellBookNewUI book = createSpellBook ();
		UITestSupport.assertLooksLikeGolden (book.getFrame (), CLICK_POINTS_GOLDEN);
		UITestSupport.click (book.getFrame (), RIGHT_PAGE_CORNER.x, RIGHT_PAGE_CORNER.y, MouseEvent.BUTTON1);
		UITestSupport.assertMatchesGolden (UITestSupport.renderWhenStill (book.getFrame (), 1), "SpellBookNewUI-afterPageCorner");
	}

	/**
	 * Clicking the red tab closes the book.  This is the one test that has to display the window, since otherwise there is
	 * nothing to close, so it puts it far off screen.
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testCloseTab () throws Exception
	{
		Assumptions.assumeFalse (GraphicsEnvironment.isHeadless (), "Needs a display, even a virtual one");

		final SpellBookNewUI book = createSpellBook ();
		final JFrame frame = book.getFrame ();
		UITestSupport.onSwingThread (() ->
		{
			frame.setLocation (-10000, -10000);
			book.setVisible (true);
		});
		assertTrue (frame.isVisible ());
		UITestSupport.assertLooksLikeGolden (frame, CLICK_POINTS_GOLDEN);

		UITestSupport.click (frame, CLOSE_TAB.x, CLOSE_TAB.y, MouseEvent.BUTTON1);
		assertFalse (frame.isVisible ());
	}
}