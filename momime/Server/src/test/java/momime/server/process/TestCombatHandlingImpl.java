package momime.server.process;

import momime.server.utils.UnitServerUtils;
import momime.server.utils.UnitAddLocation;
import momime.common.messages.UnitAddBumpTypeID;
import momime.server.DummyServerToClientConnection;
import momime.common.utils.PendingMovementUtilsImpl;
import momime.common.messages.servertoclient.PendingMovementMessage;
import momime.common.messages.servertoclient.ErasePendingMovementsMessage;
import momime.common.messages.PendingMovement;
import momime.common.messages.MomPersistentPlayerPrivateKnowledge;
import com.ndg.multiplayer.sessionbase.PlayerType;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ndg.map.coordinates.MapCoordinates3DEx;
import com.ndg.multiplayer.server.session.MultiplayerSessionServerUtils;
import com.ndg.multiplayer.server.session.PlayerServerDetails;
import com.ndg.multiplayer.sessionbase.PlayerDescription;

import momime.common.database.CommonDatabase;
import momime.common.database.UnitCombatSideID;
import momime.common.messages.FogOfWarMemory;
import momime.common.messages.MemoryUnit;
import momime.common.utils.CombatFleeChance;
import momime.common.utils.CombatFleeUtils;
import momime.common.utils.ExpandedUnitDetails;
import momime.common.utils.UnitUtils;
import momime.server.MomSessionVariables;
import momime.server.fogofwar.FogOfWarMidTurnMultiChanges;
import momime.server.fogofwar.KillUnitActionID;
import momime.server.knowledge.CombatDetails;
import momime.server.messages.MomGeneralServerKnowledge;
import momime.server.worldupdates.WorldUpdates;

/**
 * Tests the CombatHandlingImpl class
 */
@ExtendWith(MockitoExtension.class)
public final class TestCombatHandlingImpl
{
	/**
	 * @param unitURN Unit URN
	 * @param summonedInCombat Whether the unit was summoned in combat, like Phantom Warriors
	 * @return Mock unit
	 * @throws Exception If there is a problem
	 */
	private final ExpandedUnitDetails createUnit (final int unitURN, final boolean summonedInCombat) throws Exception
	{
		final ExpandedUnitDetails xu = mock (ExpandedUnitDetails.class);
		when (xu.getUnitURN ()).thenReturn (unitURN);
		when (xu.wasSummonedInCombat ()).thenReturn (summonedInCombat);
		return xu;
	}

	/**
	 * Tests the fleeFromCombat method, proving that combat summons are dispelled rather than escaping onto the overland map,
	 * whether they could have fled or not, while regular units flee as normal
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testFleeFromCombat_CombatSummonsDispelled () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);

		// Players
		final PlayerDescription attackingPd = new PlayerDescription ();
		attackingPd.setPlayerID (1);
		final PlayerServerDetails attackingPlayer = new PlayerServerDetails (attackingPd, null, null, null, null);

		final PlayerDescription defendingPd = new PlayerDescription ();
		defendingPd.setPlayerID (2);
		final PlayerServerDetails defendingPlayer = new PlayerServerDetails (defendingPd, null, null, null, null);

		final List<PlayerServerDetails> players = new ArrayList<PlayerServerDetails> ();

		final MultiplayerSessionServerUtils multiplayerSessionServerUtils = mock (MultiplayerSessionServerUtils.class);
		when (multiplayerSessionServerUtils.findPlayerWithID (players, 1, "fleeFromCombat (A)")).thenReturn (attackingPlayer);
		when (multiplayerSessionServerUtils.findPlayerWithID (players, 2, "fleeFromCombat (D)")).thenReturn (defendingPlayer);

		// Combat
		final MapCoordinates3DEx combatLocation = new MapCoordinates3DEx (20, 10, 1);
		final CombatDetails combatDetails = new CombatDetails (1, combatLocation, null, 1, 2, null, null, 0, 0, 0, 0);

		// Session variables
		final FogOfWarMemory trueMap = new FogOfWarMemory ();
		final MomGeneralServerKnowledge gsk = new MomGeneralServerKnowledge ();
		gsk.setTrueMap (trueMap);

		final WorldUpdates wu = mock (WorldUpdates.class);

		final MomSessionVariables mom = mock (MomSessionVariables.class);
		when (mom.getPlayers ()).thenReturn (players);
		when (mom.getServerDB ()).thenReturn (db);
		when (mom.getGeneralServerKnowledge ()).thenReturn (gsk);
		when (mom.getWorldUpdates ()).thenReturn (wu);

		// Attacker's units - a regular unit and a combat summon that can both easily flee, and a combat summon that can't
		final MemoryUnit regularUnit = new MemoryUnit ();
		final ExpandedUnitDetails xuRegular = createUnit (101, false);
		when (xuRegular.getMemoryUnit ()).thenReturn (regularUnit);

		final ExpandedUnitDetails xuFastSummon = createUnit (102, true);
		final ExpandedUnitDetails xuSlowSummon = createUnit (103, true);

		final Map<CombatFleeChance, List<ExpandedUnitDetails>> chances = new HashMap<CombatFleeChance, List<ExpandedUnitDetails>> ();
		chances.put (CombatFleeChance.EASILY_FLEE, Arrays.asList (xuRegular, xuFastSummon));
		chances.put (CombatFleeChance.CANNOT_FLEE, Arrays.asList (xuSlowSummon));

		final CombatFleeUtils combatFleeUtils = mock (CombatFleeUtils.class);
		when (combatFleeUtils.determineChanceOfFleeing (combatLocation, 1, players, trueMap, db)).thenReturn (chances);

		// Nothing left in combat afterwards
		final DamageProcessor damageProcessor = mock (DamageProcessor.class);
		when (damageProcessor.countUnitsInCombat (combatLocation, UnitCombatSideID.ATTACKER, trueMap.getUnit (), db)).thenReturn (0);

		// Set up object to test
		final CombatProcessing combatProcessing = mock (CombatProcessing.class);
		final FogOfWarMidTurnMultiChanges midTurnMulti = mock (FogOfWarMidTurnMultiChanges.class);
		final CombatStartAndEnd combatStartAndEnd = mock (CombatStartAndEnd.class);

		final CombatHandlingImpl handling = new CombatHandlingImpl ();
		handling.setMultiplayerSessionServerUtils (multiplayerSessionServerUtils);
		handling.setCombatFleeUtils (combatFleeUtils);
		handling.setDamageProcessor (damageProcessor);
		handling.setCombatProcessing (combatProcessing);
		handling.setFogOfWarMidTurnMultiChanges (midTurnMulti);
		handling.setCombatStartAndEnd (combatStartAndEnd);
		handling.setUnitUtils (mock (UnitUtils.class));

		// Run method - attacker flees
		handling.fleeFromCombat (combatDetails, 1, mom);

		// Both combat summons are dispelled, even the one that couldn't have fled
		verify (wu).killUnit (102, KillUnitActionID.PERMANENT_DAMAGE);
		verify (wu).killUnit (103, KillUnitActionID.PERMANENT_DAMAGE);
		verify (wu, never ()).killUnit (101, KillUnitActionID.PERMANENT_DAMAGE);

		// Only the regular unit is taken out of combat and keeps going on the overland map
		verify (combatProcessing).setUnitIntoOrTakeUnitOutOfCombat (attackingPlayer, defendingPlayer, regularUnit, combatLocation, null, null, null, null, null, mom);
		verify (midTurnMulti).switchOffSpellsCastInCombatOnUnit (101, mom);
		verify (midTurnMulti, never ()).switchOffSpellsCastInCombatOnUnit (102, mom);
		verify (midTurnMulti, never ()).switchOffSpellsCastInCombatOnUnit (103, mom);

		// Once for the summons, once for the fleeing unit
		verify (wu, times (2)).process (mom);

		// Everything left, so combat is over and the defender won
		verify (combatStartAndEnd).combatEnded (combatDetails, attackingPlayer, defendingPlayer, defendingPlayer, null, mom, false);
	}

	/**
	 * Tests the fleeFromCombat method, proving that defending units which flee to another tile forget any movement orders they had,
	 * like in the original MoM, and that a human player's client is told so
	 * @throws Exception If there is a problem
	 */
	@Test
	public final void testFleeFromCombat_DefenderForgetsMovementOrders () throws Exception
	{
		// Mock database
		final CommonDatabase db = mock (CommonDatabase.class);

		// Players
		final PlayerDescription attackingPd = new PlayerDescription ();
		attackingPd.setPlayerID (1);
		final PlayerServerDetails attackingPlayer = new PlayerServerDetails (attackingPd, null, null, null, null);

		final PlayerDescription defendingPd = new PlayerDescription ();
		defendingPd.setPlayerID (2);
		defendingPd.setPlayerType (PlayerType.HUMAN);
		final MomPersistentPlayerPrivateKnowledge defendingPriv = new MomPersistentPlayerPrivateKnowledge ();
		final PlayerServerDetails defendingPlayer = new PlayerServerDetails (defendingPd, null, defendingPriv, null, null);
		
		final DummyServerToClientConnection defendingConn = new DummyServerToClientConnection ();
		defendingPlayer.setConnection (defendingConn);

		final List<PlayerServerDetails> players = new ArrayList<PlayerServerDetails> ();

		final MultiplayerSessionServerUtils multiplayerSessionServerUtils = mock (MultiplayerSessionServerUtils.class);
		when (multiplayerSessionServerUtils.findPlayerWithID (players, 1, "fleeFromCombat (A)")).thenReturn (attackingPlayer);
		when (multiplayerSessionServerUtils.findPlayerWithID (players, 2, "fleeFromCombat (D)")).thenReturn (defendingPlayer);

		// Combat
		final MapCoordinates3DEx combatLocation = new MapCoordinates3DEx (20, 10, 1);
		final CombatDetails combatDetails = new CombatDetails (1, combatLocation, null, 1, 2, null, null, 0, 0, 0, 0);

		// Session variables
		final FogOfWarMemory trueMap = new FogOfWarMemory ();
		final MomGeneralServerKnowledge gsk = new MomGeneralServerKnowledge ();
		gsk.setTrueMap (trueMap);

		final WorldUpdates wu = mock (WorldUpdates.class);

		final MomSessionVariables mom = mock (MomSessionVariables.class);
		when (mom.getPlayers ()).thenReturn (players);
		when (mom.getServerDB ()).thenReturn (db);
		when (mom.getGeneralServerKnowledge ()).thenReturn (gsk);
		when (mom.getWorldUpdates ()).thenReturn (wu);

		// Defender's units - one with movement orders, one without, both of which can easily flee
		final MemoryUnit unitWithOrders = new MemoryUnit ();
		final ExpandedUnitDetails xuWithOrders = createUnit (101, false);
		when (xuWithOrders.getMemoryUnit ()).thenReturn (unitWithOrders);

		final MemoryUnit unitWithoutOrders = new MemoryUnit ();
		final ExpandedUnitDetails xuWithoutOrders = createUnit (102, false);
		when (xuWithoutOrders.getMemoryUnit ()).thenReturn (unitWithoutOrders);

		final Map<CombatFleeChance, List<ExpandedUnitDetails>> chances = new HashMap<CombatFleeChance, List<ExpandedUnitDetails>> ();
		chances.put (CombatFleeChance.EASILY_FLEE, Arrays.asList (xuWithOrders, xuWithoutOrders));

		final CombatFleeUtils combatFleeUtils = mock (CombatFleeUtils.class);
		when (combatFleeUtils.determineChanceOfFleeing (combatLocation, 2, players, trueMap, db)).thenReturn (chances);
		
		// Movement orders - one for the unit in combat, and one for a unit elsewhere which must be left alone
		final PendingMovement fledUnitsMove = new PendingMovement ();
		fledUnitsMove.getUnitURN ().add (101);
		defendingPriv.getPendingMovement ().add (fledUnitsMove);
		
		final PendingMovement otherMove = new PendingMovement ();
		otherMove.getUnitURN ().add (999);
		defendingPriv.getPendingMovement ().add (otherMove);

		// Where the units flee to
		final MapCoordinates3DEx fleeTo = new MapCoordinates3DEx (21, 10, 1);
		final UnitServerUtils unitServerUtils = mock (UnitServerUtils.class);
		when (unitServerUtils.findNearestLocationWhereUnitCanBeMoved (combatLocation, true, xuWithOrders, mom)).thenReturn (new UnitAddLocation (fleeTo, UnitAddBumpTypeID.BUMPED));
		when (unitServerUtils.findNearestLocationWhereUnitCanBeMoved (combatLocation, true, xuWithoutOrders, mom)).thenReturn (new UnitAddLocation (fleeTo, UnitAddBumpTypeID.BUMPED));
		
		// Both units survive fleeing
		final UnitUtils unitUtils = mock (UnitUtils.class);
		when (unitUtils.findUnitURN (101, trueMap.getUnit ())).thenReturn (unitWithOrders);
		when (unitUtils.findUnitURN (102, trueMap.getUnit ())).thenReturn (unitWithoutOrders);

		// Nothing left in combat afterwards
		final DamageProcessor damageProcessor = mock (DamageProcessor.class);
		when (damageProcessor.countUnitsInCombat (combatLocation, UnitCombatSideID.DEFENDER, trueMap.getUnit (), db)).thenReturn (0);

		// Set up object to test
		final CombatProcessing combatProcessing = mock (CombatProcessing.class);
		final FogOfWarMidTurnMultiChanges midTurnMulti = mock (FogOfWarMidTurnMultiChanges.class);
		final CombatStartAndEnd combatStartAndEnd = mock (CombatStartAndEnd.class);

		final CombatHandlingImpl handling = new CombatHandlingImpl ();
		handling.setMultiplayerSessionServerUtils (multiplayerSessionServerUtils);
		handling.setCombatFleeUtils (combatFleeUtils);
		handling.setDamageProcessor (damageProcessor);
		handling.setCombatProcessing (combatProcessing);
		handling.setFogOfWarMidTurnMultiChanges (midTurnMulti);
		handling.setCombatStartAndEnd (combatStartAndEnd);
		handling.setUnitUtils (unitUtils);
		handling.setUnitServerUtils (unitServerUtils);
		handling.setPendingMovementUtils (new PendingMovementUtilsImpl ());

		// Run method - defender flees
		handling.fleeFromCombat (combatDetails, 2, mom);

		// Both units fled to the next tile
		verify (midTurnMulti).moveUnitStackOneCellOnServerAndClients (Arrays.asList (unitWithOrders), defendingPlayer, combatLocation, fleeTo, mom);
		verify (midTurnMulti).moveUnitStackOneCellOnServerAndClients (Arrays.asList (unitWithoutOrders), defendingPlayer, combatLocation, fleeTo, mom);

		// The fled unit's orders are gone, but the other unit's are still there
		assertEquals (1, defendingPriv.getPendingMovement ().size ());
		assertSame (otherMove, defendingPriv.getPendingMovement ().get (0));
		
		// Client was told to wipe its movement orders and was sent the ones that are left
		assertEquals (2, defendingConn.getMessages ().size ());
		assertEquals (ErasePendingMovementsMessage.class, defendingConn.getMessages ().get (0).getClass ());
		final PendingMovementMessage resent = (PendingMovementMessage) defendingConn.getMessages ().get (1);
		assertSame (otherMove, resent.getPendingMovement ());

		// Everything left, so combat is over and the attacker won
		verify (combatStartAndEnd).combatEnded (combatDetails, attackingPlayer, defendingPlayer, attackingPlayer, null, mom, false);
	}
}
