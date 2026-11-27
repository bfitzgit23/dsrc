package script.library;

import script.*;

/**
 * SWG Evolve style Jedi unlock: the Path of the Jedi.
 *
 * Five phases, tracked as the player actually plays:
 *
 *   Phase 1  Earn badges and explore
 *              - the Jedi exploration badge
 *              - Jabba's theme park badge
 *              - fifty badges in the badge book
 *   Phase 2  Complete the four Jedi collections
 *              - Jedi Artifact Collection: Waist Pack
 *              - Jedi Artifact Collection: Meditative Discipline
 *              - The Story of Count Dooku
 *              - Order 66
 *   Phase 3  Defeat the heroic bosses
 *              - ten clears of each of the five original heroics, which the
 *                server already records as heroic collections
 *   Phase 4  Visit Force shrines on ten different planets
 *   Phase 5  Collect the relics of the elders; this phase completes itself
 *              once the first four are done, exactly like the Evolve wiki
 *              describes it
 *
 * Progress is fed from three existing choke points: badge.grantBadge,
 * collection.grantCollectionReward and the shrine meditation in
 * theme_park.jedi_trials.force_shrine.  Nothing here polls or fakes progress.
 *
 * When all five phases are complete the player is handed the Ancient
 * Knowledge holocron.  Using it twice performs Evolve's two step unlock: the
 * first use authorises the character (Evolve marks the account for the eighth
 * slot at this point), the second use turns the character into a Jedi.
 */
public class jedi_path_evolve extends script.base_script
{
    public jedi_path_evolve()
    {
    }

    public static final String CONFIG_SECTION = "GameServer";
    public static final String CONFIG_KEY = "evolveJediUnlock";

    public static final String VAR_BADGES = "evolve.jedi.badges";
    public static final String VAR_BADGE_JEDI = "evolve.jedi.badge.jediExploration";
    public static final String VAR_BADGE_JABBA = "evolve.jedi.badge.jabba";
    public static final String VAR_COLLECTION = "evolve.jedi.collection.";
    public static final String VAR_HEROIC = "evolve.jedi.heroic.";
    public static final String VAR_RELICS = "evolve.jedi.relics";
    public static final String VAR_SHRINE_MASK = "evolve.jedi.shrineMask";
    public static final String VAR_APPROVED = "evolve.jedi.approved";
    public static final String VAR_GRANTED = "evolve.jedi.granted";
    public static final String VAR_UNLOCKED = "evolve.jedi.unlocked";

    public static final int PHASE1_BADGES_REQUIRED = 50;
    public static final int PHASE3_HEROICS_REQUIRED = 5;
    public static final int PHASE4_PLANETS_REQUIRED = 10;
    public static final int MAX_BADGE_COUNT = 500;

    /** Collection slots added by ghosts_patch_05.tre, one per phase. */
    private static final String[] PHASE_SLOTS =
    {
        "evolve_pj_slot_awakening",
        "evolve_pj_slot_understanding",
        "evolve_pj_slot_serenity",
        "evolve_pj_slot_sacrifice",
        "evolve_pj_slot_transcendence"
    };

    private static final String VAR_PHASE_SLOT = "evolve.jedi.slot.";

    public static final String ANCIENT_HOLOCRON = "object/tangible/jedi/jedi_holocron_generic.iff";
    public static final String ANCIENT_HOLOCRON_SCRIPT = "object.evolve_ancient_holocron";
    public static final String ENCLAVE_HOLOCRON_SCRIPT = "object.evolve_enclave_holocron";

    /** Phase 2 collection keys, matched against the collection name. */
    private static final String[] PHASE2_KEYS =
    {
        "waist_pack",
        "meditative_discipline",
        "dooku",
        "order_66"
    };

    private static final String[] PHASE2_NAMES =
    {
        "Jedi Artifact Collection: Waist Pack",
        "Jedi Artifact Collection: Meditative Discipline",
        "The Story of Count Dooku",
        "Order 66"
    };

    /** Phase 3 boss keys, matched against the heroic collection name. */
    private static final String[][] HEROIC_KEYS =
    {
        { "tusken", "tusken_king" },
        { "star_destroyer", "isd" },
        { "exar_kun", "exar" },
        { "axkva", "axkva_min" },
        { "ig_88", "ig88" }
    };

    private static final String[] HEROIC_NAMES =
    {
        "Tusken King",
        "Imperial Star Destroyer",
        "Exar Kun",
        "Axkva Min",
        "IG-88"
    };

    /** Planets that carry a Force shrine; any ten of them count. */
    public static final String[] SHRINE_PLANETS =
    {
        "corellia",
        "tatooine",
        "naboo",
        "dantooine",
        "dathomir",
        "yavin4",
        "endor",
        "lok",
        "talus",
        "rori",
        "kashyyyk_main",
        "mustafar"
    };

    public static boolean isEnabled() throws InterruptedException
    {
        String config = getConfigSetting(CONFIG_SECTION, CONFIG_KEY);
        return config != null && (config.equals("1") || config.equalsIgnoreCase("true"));
    }

    // ------------------------------------------------------------------
    // Event feeds
    // ------------------------------------------------------------------

    /** Called from badge.grantBadge for every badge the player earns. */
    public static void onBadgeGranted(obj_id player, String badge) throws InterruptedException
    {
        if (!isEnabled() || !isIdValid(player) || badge == null)
        {
            return;
        }
        int count = hasObjVar(player, VAR_BADGES) ? getIntObjVar(player, VAR_BADGES) : 0;
        if (count < MAX_BADGE_COUNT)
        {
            setObjVar(player, VAR_BADGES, count + 1);
        }
        String lower = lower(badge);
        if (lower.indexOf("jedi_exploration") >= 0 || (lower.indexOf("jedi") >= 0 && lower.indexOf("exploration") >= 0))
        {
            setObjVar(player, VAR_BADGE_JEDI, 1);
        }
        if (lower.indexOf("jabba") >= 0)
        {
            setObjVar(player, VAR_BADGE_JABBA, 1);
        }
        maybeGrantUnlockItem(player);
    }

    /** Called from collection.grantCollectionReward when a collection completes. */
    public static void onCollectionCompleted(obj_id player, String collectionName) throws InterruptedException
    {
        if (!isEnabled() || !isIdValid(player) || collectionName == null)
        {
            return;
        }
        String lower = lower(collectionName);
        for (int i = 0; i < PHASE2_KEYS.length; ++i)
        {
            if (lower.indexOf(PHASE2_KEYS[i]) >= 0)
            {
                setObjVar(player, VAR_COLLECTION + PHASE2_KEYS[i], 1);
            }
        }
        for (int i = 0; i < HEROIC_KEYS.length; ++i)
        {
            for (int j = 0; j < HEROIC_KEYS[i].length; ++j)
            {
                if (lower.indexOf(HEROIC_KEYS[i][j]) >= 0)
                {
                    setObjVar(player, VAR_HEROIC + i, 1);
                    break;
                }
            }
        }
        if (lower.indexOf("relic") >= 0)
        {
            int relics = hasObjVar(player, VAR_RELICS) ? getIntObjVar(player, VAR_RELICS) : 0;
            setObjVar(player, VAR_RELICS, relics + 1);
        }
        maybeGrantUnlockItem(player);
    }

    /** Called when a player meditates at a Force shrine. */
    public static void onShrineVisit(obj_id player, String sceneName) throws InterruptedException
    {
        if (!isEnabled() || !isIdValid(player) || sceneName == null)
        {
            return;
        }
        int index = -1;
        for (int i = 0; i < SHRINE_PLANETS.length; ++i)
        {
            if (SHRINE_PLANETS[i].equals(sceneName))
            {
                index = i;
                break;
            }
        }
        if (index < 0)
        {
            return;
        }
        int mask = hasObjVar(player, VAR_SHRINE_MASK) ? getIntObjVar(player, VAR_SHRINE_MASK) : 0;
        int bit = 1 << index;
        if ((mask & bit) == 0)
        {
            setObjVar(player, VAR_SHRINE_MASK, mask | bit);
            int visited = getShrineCount(player);
            sendSystemMessage(player, "Path of the Jedi: Force shrine on " + sceneName + " recorded (" + visited + " of " + PHASE4_PLANETS_REQUIRED + " planets).", null);
            maybeGrantUnlockItem(player);
        }
    }

    // ------------------------------------------------------------------
    // Phase evaluation
    // ------------------------------------------------------------------

    public static int getBadgeCount(obj_id player) throws InterruptedException
    {
        return hasObjVar(player, VAR_BADGES) ? getIntObjVar(player, VAR_BADGES) : 0;
    }

    public static boolean hasJediExplorationBadge(obj_id player) throws InterruptedException
    {
        return hasObjVar(player, VAR_BADGE_JEDI);
    }

    public static boolean hasJabbaBadge(obj_id player) throws InterruptedException
    {
        return hasObjVar(player, VAR_BADGE_JABBA);
    }

    public static int getPhase2Count(obj_id player) throws InterruptedException
    {
        int count = 0;
        for (int i = 0; i < PHASE2_KEYS.length; ++i)
        {
            if (hasObjVar(player, VAR_COLLECTION + PHASE2_KEYS[i]))
            {
                ++count;
            }
        }
        return count;
    }

    public static int getHeroicCount(obj_id player) throws InterruptedException
    {
        int count = 0;
        for (int i = 0; i < HEROIC_KEYS.length; ++i)
        {
            if (hasObjVar(player, VAR_HEROIC + i))
            {
                ++count;
            }
        }
        return count;
    }

    public static int getShrineCount(obj_id player) throws InterruptedException
    {
        int mask = hasObjVar(player, VAR_SHRINE_MASK) ? getIntObjVar(player, VAR_SHRINE_MASK) : 0;
        int count = 0;
        for (int i = 0; i < SHRINE_PLANETS.length; ++i)
        {
            if ((mask & (1 << i)) != 0)
            {
                ++count;
            }
        }
        return count;
    }

    public static boolean isPhase1Complete(obj_id player) throws InterruptedException
    {
        return getBadgeCount(player) >= PHASE1_BADGES_REQUIRED && hasJediExplorationBadge(player) && hasJabbaBadge(player);
    }

    public static boolean isPhase2Complete(obj_id player) throws InterruptedException
    {
        return getPhase2Count(player) >= PHASE2_KEYS.length;
    }

    public static boolean isPhase3Complete(obj_id player) throws InterruptedException
    {
        return getHeroicCount(player) >= PHASE3_HEROICS_REQUIRED;
    }

    public static boolean isPhase4Complete(obj_id player) throws InterruptedException
    {
        return getShrineCount(player) >= PHASE4_PLANETS_REQUIRED;
    }

    public static boolean isPhase5Complete(obj_id player) throws InterruptedException
    {
        return isPhase1Complete(player) && isPhase2Complete(player) && isPhase3Complete(player) && isPhase4Complete(player);
    }

    public static boolean isUnlockComplete(obj_id player) throws InterruptedException
    {
        return isPhase5Complete(player);
    }

    public static String getProgressReport(obj_id player) throws InterruptedException
    {
        StringBuffer buffer = new StringBuffer();
        buffer.append("--- Path of the Jedi ---\n");
        buffer.append("Phase 1 badges: ").append(getBadgeCount(player)).append("/").append(PHASE1_BADGES_REQUIRED)
              .append(" (Jedi exploration badge: ").append(hasJediExplorationBadge(player) ? "yes" : "no")
              .append(", Jabba theme park: ").append(hasJabbaBadge(player) ? "yes" : "no").append(")\n");
        buffer.append("Phase 2 collections: ").append(getPhase2Count(player)).append("/").append(PHASE2_KEYS.length).append("\n");
        int heroic = getHeroicCount(player);
        for (int i = 0; i < HEROIC_NAMES.length; ++i)
        {
            buffer.append("    ").append(HEROIC_NAMES[i]).append(": ").append(hasObjVar(player, VAR_HEROIC + i) ? "complete" : "not complete").append("\n");
        }
        buffer.append("Phase 3 heroics: ").append(heroic).append("/").append(PHASE3_HEROICS_REQUIRED).append("\n");
        buffer.append("Phase 4 shrines: ").append(getShrineCount(player)).append("/").append(PHASE4_PLANETS_REQUIRED).append("\n");
        buffer.append("Phase 5 relics: ").append(hasObjVar(player, VAR_RELICS) ? getIntObjVar(player, VAR_RELICS) : 0).append("\n");
        buffer.append(isUnlockComplete(player) ? "The path is complete. Use the Ancient Knowledge holocron." : "The path is not yet complete.");
        return buffer.toString();
    }

    public static void sendProgress(obj_id player) throws InterruptedException
    {
        String[] lines = split(getProgressReport(player), '\n');
        for (int i = 0; i < lines.length; ++i)
        {
            if (lines[i] != null && lines[i].length() > 0)
            {
                sendSystemMessage(player, lines[i], null);
            }
        }
    }

    // ------------------------------------------------------------------
    // Rewards and conversion
    // ------------------------------------------------------------------

    /**
     * Mirrors completed phases into the Collections journal.  The slots live in
     * the datatable shipped by ghosts_patch_05.tre and are granted once each, so
     * the player can watch the Path of the Jedi fill in as they play.
     */
    private static void syncCollectionSlots(obj_id player) throws InterruptedException
    {
        if (!isEnabled() || !isIdValid(player))
        {
            return;
        }
        boolean[] done = new boolean[PHASE_SLOTS.length];
        done[0] = isPhase1Complete(player);
        done[1] = isPhase2Complete(player);
        done[2] = isPhase3Complete(player);
        done[3] = isPhase4Complete(player);
        done[4] = isPhase5Complete(player);
        for (int i = 0; i < PHASE_SLOTS.length; ++i)
        {
            if (!done[i] || hasObjVar(player, VAR_PHASE_SLOT + i))
            {
                continue;
            }
            setObjVar(player, VAR_PHASE_SLOT + i, 1);
            modifyCollectionSlotValue(player, PHASE_SLOTS[i], 1);
            sendSystemMessage(player, "Path of the Jedi: trial " + (i + 1) + " of " + PHASE_SLOTS.length + " recorded in your Collections journal.", null);
            CustomerServiceLog("evolve_jedi", "%TU completed Path of the Jedi trial " + (i + 1) + ".", player, null);
        }
    }

    private static void maybeGrantUnlockItem(obj_id player) throws InterruptedException
    {
        syncCollectionSlots(player);
        if (!isUnlockComplete(player) || hasObjVar(player, VAR_GRANTED))
        {
            return;
        }
        setObjVar(player, VAR_GRANTED, 1);
        obj_id inventory = utils.getInventoryContainer(player);
        obj_id holocron = createObject(ANCIENT_HOLOCRON, inventory, "");
        if (!isIdValid(holocron))
        {
            sendSystemMessage(player, "Path of the Jedi: you are ready, but your inventory is full. Make room and speak to a Force shrine again.", null);
            removeObjVar(player, VAR_GRANTED);
            return;
        }
        attachScript(holocron, ANCIENT_HOLOCRON_SCRIPT);
        setObjVar(holocron, "evolve.item", "ancient_knowledge");
        sendSystemMessage(player, "Path of the Jedi: all five phases are complete. The Ancient Knowledge holocron has been placed in your inventory.", null);
        CustomerServiceLog("evolve_jedi", "%TU completed the Path of the Jedi and received the Ancient Knowledge holocron.", player, null);
    }

    public static boolean isApproved(obj_id player) throws InterruptedException
    {
        return hasObjVar(player, VAR_APPROVED);
    }

    /**
     * First use of the Ancient Knowledge holocron (Evolve step 1).  Marks the
     * character as the account's Jedi-eligible character and asks them to
     * occupy the unlocked slot before coming back for step 2.
     */
    public static boolean approveUnlock(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || isApproved(player))
        {
            return false;
        }
        setObjVar(player, VAR_APPROVED, 1);
        // Evolve step 1: mark the account for the unlocked (eighth) character
        // slot.  addJediSlot is the Java binding for PlayerObject::addJediToAccount,
        // which asks LoginServer to call login.set_character_slots(..., 2, 1).
        addJediSlot(player);
        sendSystemMessage(player, "The holocron recognises your trials. Your account has been marked for its unlocked character slot. Use the holocron once more to become a Jedi.", null);
        CustomerServiceLog("evolve_jedi", "%TU was approved for the account's unlocked character slot.", player, null);
        return true;
    }

    /**
     * Second use of the Ancient Knowledge holocron (Evolve step 2): the
     * character becomes a Jedi and receives the enclave holocrons.
     */
    public static boolean convertToJedi(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player))
        {
            return false;
        }
        if (!isApproved(player))
        {
            sendSystemMessage(player, "The holocron is dormant. Complete the Path of the Jedi first.", null);
            return false;
        }
        if (getJediState(player) >= JEDI_STATE_JEDI || hasObjVar(player, VAR_UNLOCKED))
        {
            sendSystemMessage(player, "You are already a Jedi.", null);
            return false;
        }
        setJediState(player, JEDI_STATE_JEDI);
        setMaxForcePower(player, 10);
        setForcePowerRegenRate(player, 1);
        grantSkill(player, "force_title_jedi_novice");
        grantSkill(player, "force_title_jedi_rank_01");
        setObjVar(player, VAR_UNLOCKED, 1);
        grantEnclaveHolocrons(player);
        CustomerServiceLog("evolve_jedi", "%TU used the Ancient Knowledge holocron and became a Jedi.", player, null);
        return true;
    }

    private static void grantEnclaveHolocrons(obj_id player) throws InterruptedException
    {
        obj_id inventory = utils.getInventoryContainer(player);
        obj_id light = createObject(ANCIENT_HOLOCRON, inventory, "");
        obj_id dark = createObject(ANCIENT_HOLOCRON, inventory, "");
        if (isIdValid(light))
        {
            attachScript(light, ENCLAVE_HOLOCRON_SCRIPT);
            setObjVar(light, "evolve.item", "light_enclave");
            setObjVar(light, "evolve.enclave", frs_evolve.ENCLAVE_LIGHT);
        }
        if (isIdValid(dark))
        {
            attachScript(dark, ENCLAVE_HOLOCRON_SCRIPT);
            setObjVar(dark, "evolve.item", "dark_enclave");
            setObjVar(dark, "evolve.enclave", frs_evolve.ENCLAVE_DARK);
        }
        sendSystemMessage(player, "The Force awakens in you. You are a Jedi. The holocrons of the Light and Dark Enclaves are yours; use one to join the Force Ranking System.", null);
    }

    private static String lower(String value)
    {
        return value == null ? "" : value.toLowerCase();
    }
}
