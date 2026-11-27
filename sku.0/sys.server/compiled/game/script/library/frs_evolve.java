package script.library;

import script.*;

/**
 * SWG Evolve style Force Ranking System.
 *
 * The retail NGE Force Ranking System that ships with this tree is a council
 * seat system: twenty seats, petitions, votes and challenges.  Evolve's FRS is
 * a simple ladder instead, which is what this class implements:
 *
 *   - six ranks per enclave (Padawan -> Council)
 *   - FRS XP earned only by killing members of the opposing enclave
 *   - FRS tokens earned per kill, spent at the enclave vendors
 *   - a weekly cap on both, so the last ranks take several weeks
 *   - weekly decay above the floor of the current rank
 *   - a bounty that grows with every kill and is paid by the bounty system
 *   - rank 1 is only "visible" while robed and holding a lit saber,
 *     rank 2+ is permanently declared
 *   - resigning gives up the rank and the declaration
 *
 * All state is persisted on the player so it survives restarts.  Weekly
 * bookkeeping is keyed on the week index of getGameTime(), which makes the
 * rollover idempotent no matter how often it is called.
 *
 * The whole system is dormant unless GameServer.evolveFRS is switched on.
 */
public class frs_evolve extends script.base_script
{
    public frs_evolve()
    {
    }

    public static final String CONFIG_SECTION = "GameServer";
    public static final String CONFIG_KEY = "evolveFRS";

    public static final int ENCLAVE_NONE = 0;
    public static final int ENCLAVE_LIGHT = 1;
    public static final int ENCLAVE_DARK = 2;

    public static final int MAX_RANK = 6;

    public static final String VAR_ENCLAVE = "evolve.frs.enclave";
    public static final String VAR_XP = "evolve.frs.xp";
    public static final String VAR_TOKENS = "evolve.frs.tokens";
    public static final String VAR_RANK = "evolve.frs.rank";
    public static final String VAR_WEEK = "evolve.frs.week";
    public static final String VAR_WEEK_XP = "evolve.frs.weekXp";
    public static final String VAR_WEEK_TOKENS = "evolve.frs.weekTokens";
    public static final String VAR_BOUNTY = "evolve.frs.bounty";

    public static final int WEEK_SECONDS = 604800;
    public static final int WEEKLY_XP_CAP = 8000;
    public static final int WEEKLY_TOKEN_CAP = 80;
    public static final int DECAY_PERCENT = 12;

    public static final int KILL_BASE_XP = 300;
    public static final int KILL_XP_PER_RANK = 50;
    public static final int KILL_TOKENS = 5;
    public static final int BOUNTY_PER_RANK = 500;
    public static final int MIN_BOUNTY = 500;

    /** Cumulative FRS XP needed for each rank.  Index 0 is unused. */
    public static final int[] RANK_XP =
    {
        0, 0, 2500, 6000, 11000, 17000, 24000
    };

    public static final String[] RANK_NAMES_LIGHT =
    {
        "None",
        "Jedi Padawan",
        "Jedi Knight",
        "Jedi Sentinel",
        "Jedi Consular",
        "Jedi Arbiter",
        "Jedi Council"
    };

    public static final String[] RANK_NAMES_DARK =
    {
        "None",
        "Dark Jedi Padawan",
        "Dark Jedi Knight",
        "Dark Jedi Enforcer",
        "Dark Jedi Templar",
        "Dark Jedi Oppressor",
        "Dark Jedi Council"
    };

    private static final String[] RANK_TITLE_SKILLS =
    {
        "",
        "force_title_jedi_rank_01",
        "force_title_jedi_rank_02",
        "force_title_jedi_rank_03",
        "force_title_jedi_rank_04",
        "force_title_jedi_master",
        "force_title_jedi_master"
    };

    public static boolean isEnabled() throws InterruptedException
    {
        String config = getConfigSetting(CONFIG_SECTION, CONFIG_KEY);
        return config != null && (config.equals("1") || config.equalsIgnoreCase("true"));
    }

    public static int getEnclave(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player))
        {
            return ENCLAVE_NONE;
        }
        if (!hasObjVar(player, VAR_ENCLAVE))
        {
            return ENCLAVE_NONE;
        }
        return getIntObjVar(player, VAR_ENCLAVE);
    }

    public static boolean isForceRanked(obj_id player) throws InterruptedException
    {
        return getEnclave(player) != ENCLAVE_NONE;
    }

    public static int getXp(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !hasObjVar(player, VAR_XP))
        {
            return 0;
        }
        int xp = getIntObjVar(player, VAR_XP);
        return xp < 0 ? 0 : xp;
    }

    public static int getTokens(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !hasObjVar(player, VAR_TOKENS))
        {
            return 0;
        }
        int tokens = getIntObjVar(player, VAR_TOKENS);
        return tokens < 0 ? 0 : tokens;
    }

    public static int getBounty(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !hasObjVar(player, VAR_BOUNTY))
        {
            return 0;
        }
        return getIntObjVar(player, VAR_BOUNTY);
    }

    public static int getRankForXp(int xp)
    {
        int rank = 1;
        for (int i = MAX_RANK; i >= 1; --i)
        {
            if (xp >= RANK_XP[i])
            {
                rank = i;
                break;
            }
        }
        return rank;
    }

    public static int getRank(obj_id player) throws InterruptedException
    {
        if (!isForceRanked(player))
        {
            return 0;
        }
        return getRankForXp(getXp(player));
    }

    public static String getRankName(int rank, int enclave)
    {
        if (rank < 0 || rank > MAX_RANK)
        {
            rank = 0;
        }
        if (enclave == ENCLAVE_DARK)
        {
            return RANK_NAMES_DARK[rank];
        }
        return RANK_NAMES_LIGHT[rank];
    }

    public static String getEnclaveName(int enclave)
    {
        if (enclave == ENCLAVE_LIGHT)
        {
            return "the Light Enclave";
        }
        if (enclave == ENCLAVE_DARK)
        {
            return "the Dark Enclave";
        }
        return "no enclave";
    }

    public static int getXpIntoRank(int xp)
    {
        int rank = getRankForXp(xp);
        return xp - RANK_XP[rank];
    }

    public static int getXpForNextRank(int xp)
    {
        int rank = getRankForXp(xp);
        if (rank >= MAX_RANK)
        {
            return 0;
        }
        return RANK_XP[rank + 1] - xp;
    }

    /**
     * Enrols a Jedi in one of the enclaves.  Grants the rank 1 title and makes
     * the character declared, which is the Evolve visibility rule.
     */
    public static boolean joinEnclave(obj_id player, int enclave) throws InterruptedException
    {
        if (!isEnabled() || !isIdValid(player) || !isPlayer(player))
        {
            return false;
        }
        if (enclave != ENCLAVE_LIGHT && enclave != ENCLAVE_DARK)
        {
            return false;
        }
        if (isForceRanked(player))
        {
            sendSystemMessage(player, "You already belong to " + getEnclaveName(getEnclave(player)) + ".", null);
            return false;
        }
        if (getJediState(player) < JEDI_STATE_JEDI)
        {
            sendSystemMessage(player, "Only a Jedi may join a Force enclave.", null);
            return false;
        }
        setObjVar(player, VAR_ENCLAVE, enclave);
        setObjVar(player, VAR_XP, 0);
        setObjVar(player, VAR_TOKENS, 0);
        setObjVar(player, VAR_RANK, 1);
        setObjVar(player, VAR_WEEK, getGameTime() / WEEK_SECONDS);
        setObjVar(player, VAR_WEEK_XP, 0);
        setObjVar(player, VAR_WEEK_TOKENS, 0);
        setObjVar(player, VAR_BOUNTY, 0);
        setJediBountyValue(player, 0);
        pvpMakeDeclared(player);
        refreshRank(player);
        attachScript(player, "systems.gcw.player_frs_evolve");
        sendSystemMessage(player, "You have joined " + getEnclaveName(enclave) + ". You are now " + getRankName(1, enclave) + ".", null);
        CustomerServiceLog("evolve_frs", "%TU joined " + getEnclaveName(enclave) + ".", player, null);
        return true;
    }

    /**
     * Evolve's /resignFromFRS: drops the rank, the titles, the bounty and the
     * declaration, and leaves the character a plain PvE Jedi again.
     */
    public static boolean resign(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isForceRanked(player))
        {
            return false;
        }
        int enclave = getEnclave(player);
        revokeRankTitles(player);
        removeObjVar(player, VAR_ENCLAVE);
        removeObjVar(player, VAR_XP);
        removeObjVar(player, VAR_TOKENS);
        removeObjVar(player, VAR_RANK);
        removeObjVar(player, VAR_WEEK);
        removeObjVar(player, VAR_WEEK_XP);
        removeObjVar(player, VAR_WEEK_TOKENS);
        removeObjVar(player, VAR_BOUNTY);
        setJediBountyValue(player, 0);
        pvpMakeNeutral(player);
        if (hasScript(player, "systems.gcw.player_frs_evolve"))
        {
            detachScript(player, "systems.gcw.player_frs_evolve");
        }
        sendSystemMessage(player, "You have resigned from the Force Ranking System. You keep your Jedi skills, but you no longer hold a rank in " + getEnclaveName(enclave) + ".", null);
        CustomerServiceLog("evolve_frs", "%TU resigned from " + getEnclaveName(enclave) + ".", player, null);
        return true;
    }

    private static void revokeRankTitles(obj_id player) throws InterruptedException
    {
        for (int i = 1; i < RANK_TITLE_SKILLS.length; ++i)
        {
            String skill = RANK_TITLE_SKILLS[i];
            if (skill != null && skill.length() > 0 && hasSkill(player, skill))
            {
                revokeSkill(player, skill);
            }
        }
    }

    /** Recalculates rank from XP and keeps the title skill in step. */
    public static int refreshRank(obj_id player) throws InterruptedException
    {
        if (!isForceRanked(player))
        {
            return 0;
        }
        int rank = getRankForXp(getXp(player));
        int stored = hasObjVar(player, VAR_RANK) ? getIntObjVar(player, VAR_RANK) : 0;
        if (rank == stored)
        {
            return rank;
        }
        setObjVar(player, VAR_RANK, rank);
        int enclave = getEnclave(player);
        revokeRankTitles(player);
        String skill = (rank >= 1 && rank < RANK_TITLE_SKILLS.length) ? RANK_TITLE_SKILLS[rank] : null;
        if (skill != null && skill.length() > 0)
        {
            grantSkill(player, skill);
        }
        if (rank > stored)
        {
            sendSystemMessage(player, "You have risen to " + getRankName(rank, enclave) + ".", null);
            CustomerServiceLog("evolve_frs", "%TU rose to FRS rank " + rank + " (" + getRankName(rank, enclave) + ").", player, null);
        }
        else if (rank < stored && rank >= 1)
        {
            sendSystemMessage(player, "You have fallen to " + getRankName(rank, enclave) + ".", null);
            CustomerServiceLog("evolve_frs", "%TU fell to FRS rank " + rank + " (" + getRankName(rank, enclave) + ").", player, null);
        }
        return rank;
    }

    /** Adds XP, honouring the weekly cap.  Returns the amount actually added. */
    public static int addXp(obj_id player, int amount) throws InterruptedException
    {
        if (!isForceRanked(player) || amount <= 0)
        {
            return 0;
        }
        int weekly = hasObjVar(player, VAR_WEEK_XP) ? getIntObjVar(player, VAR_WEEK_XP) : 0;
        int allowed = WEEKLY_XP_CAP - weekly;
        if (allowed <= 0)
        {
            return 0;
        }
        if (amount > allowed)
        {
            amount = allowed;
        }
        setObjVar(player, VAR_WEEK_XP, weekly + amount);
        setObjVar(player, VAR_XP, getXp(player) + amount);
        refreshRank(player);
        return amount;
    }

    /** Adds FRS tokens, honouring the weekly cap.  Returns the amount added. */
    public static int addTokens(obj_id player, int amount) throws InterruptedException
    {
        if (!isForceRanked(player) || amount <= 0)
        {
            return 0;
        }
        int weekly = hasObjVar(player, VAR_WEEK_TOKENS) ? getIntObjVar(player, VAR_WEEK_TOKENS) : 0;
        int allowed = WEEKLY_TOKEN_CAP - weekly;
        if (allowed <= 0)
        {
            return 0;
        }
        if (amount > allowed)
        {
            amount = allowed;
        }
        setObjVar(player, VAR_WEEK_TOKENS, weekly + amount);
        setObjVar(player, VAR_TOKENS, getTokens(player) + amount);
        return amount;
    }

    /**
     * Applies the weekly decay and clears the weekly counters, once per week.
     * Safe to call as often as you like.
     */
    public static void applyWeeklyMaintenance(obj_id player) throws InterruptedException
    {
        if (!isForceRanked(player))
        {
            return;
        }
        int week = getGameTime() / WEEK_SECONDS;
        int stored = hasObjVar(player, VAR_WEEK) ? getIntObjVar(player, VAR_WEEK) : 0;
        if (week <= stored)
        {
            return;
        }
        setObjVar(player, VAR_WEEK, week);
        setObjVar(player, VAR_WEEK_XP, 0);
        setObjVar(player, VAR_WEEK_TOKENS, 0);
        int xp = getXp(player);
        int rank = getRankForXp(xp);
        int floor = RANK_XP[rank];
        int decayable = xp - floor;
        if (decayable > 0)
        {
            int decay = (decayable * DECAY_PERCENT) / 100;
            if (decay > 0)
            {
                setObjVar(player, VAR_XP, xp - decay);
                sendSystemMessage(player, "A week has passed and " + decay + " FRS XP has decayed.", null);
            }
        }
        refreshRank(player);
    }

    /**
     * Credits a PvP kill.  Called from pvp.adjustPvPRatings once the kill has
     * been registered, so the anti-farm throttle is already applied.
     */
    public static boolean awardKill(obj_id killer, obj_id victim) throws InterruptedException
    {
        if (!isEnabled() || !isIdValid(killer) || !isIdValid(victim) || killer == victim)
        {
            return false;
        }
        if (!isPlayer(killer) || !isPlayer(victim))
        {
            return false;
        }
        int killerEnclave = getEnclave(killer);
        int victimEnclave = getEnclave(victim);
        if (killerEnclave == ENCLAVE_NONE || victimEnclave == ENCLAVE_NONE || killerEnclave == victimEnclave)
        {
            return false;
        }
        applyWeeklyMaintenance(killer);
        applyWeeklyMaintenance(victim);

        int victimRank = getRank(victim);
        if (victimRank < 1)
        {
            victimRank = 1;
        }
        int xpAward = KILL_BASE_XP + (KILL_XP_PER_RANK * victimRank);
        int xpApplied = addXp(killer, xpAward);
        int tokensApplied = addTokens(killer, KILL_TOKENS);

        int bounty = getBounty(victim) + Math.max(MIN_BOUNTY, BOUNTY_PER_RANK * victimRank);
        setObjVar(victim, VAR_BOUNTY, bounty);
        setJediBountyValue(victim, bounty);

        if (xpApplied > 0 || tokensApplied > 0)
        {
            sendSystemMessage(killer, "FRS: " + xpApplied + " XP and " + tokensApplied + " tokens for the death of " + getRankName(victimRank, victimEnclave) + " " + getPlayerName(victim) + ".", null);
        }
        else
        {
            sendSystemMessage(killer, "FRS: you have reached this week's FRS XP cap.", null);
        }
        sendSystemMessage(victim, "FRS: a bounty of " + bounty + " credits now rests on your head.", null);
        CustomerServiceLog("evolve_frs", "FRS kill: %TU killed " + getPlayerName(victim) + " (" + getRankName(victimRank, victimEnclave) + ") for " + xpApplied + " XP and " + tokensApplied + " tokens.", killer, victim);
        return true;
    }

    /**
     * Evolve visibility: rank 1 is only attackable while wearing a robe and
     * holding a lightsaber, rank 2 and above is always declared.
     */
    public static boolean isVisibleToOtherPlayers(obj_id player) throws InterruptedException
    {
        int rank = getRank(player);
        if (rank < 1)
        {
            return false;
        }
        if (rank >= 2)
        {
            return true;
        }
        obj_id chest = getObjectInSlot(player, "chest");
        if (!isIdValid(chest))
        {
            return false;
        }
        String chestTemplate = getTemplateName(chest);
        if (chestTemplate == null || chestTemplate.indexOf("robe") < 0)
        {
            return false;
        }
        obj_id weapon = getObjectInSlot(player, "hold_r");
        if (!isIdValid(weapon))
        {
            return false;
        }
        String weaponTemplate = getTemplateName(weapon);
        return weaponTemplate != null && weaponTemplate.indexOf("lightsaber") >= 0;
    }

    /** Writes the full FRS status to the player's chat window. */
    public static void sendStatus(obj_id player) throws InterruptedException
    {
        if (!isEnabled())
        {
            sendSystemMessage(player, "The Force Ranking System is not enabled on this server.", null);
            return;
        }
        int enclave = getEnclave(player);
        if (enclave == ENCLAVE_NONE)
        {
            sendSystemMessage(player, "You are not a member of the Force Ranking System. Use a Light or Dark Enclave holocron to join.", null);
            return;
        }
        int xp = getXp(player);
        int rank = getRankForXp(xp);
        int next = getXpForNextRank(xp);
        int weeklyXp = hasObjVar(player, VAR_WEEK_XP) ? getIntObjVar(player, VAR_WEEK_XP) : 0;
        int weeklyTokens = hasObjVar(player, VAR_WEEK_TOKENS) ? getIntObjVar(player, VAR_WEEK_TOKENS) : 0;
        sendSystemMessage(player, "--- Force Ranking System ---", null);
        sendSystemMessage(player, "Enclave: " + getEnclaveName(enclave), null);
        sendSystemMessage(player, "Rank: " + getRankName(rank, enclave) + " (" + rank + " of " + MAX_RANK + ")", null);
        sendSystemMessage(player, "FRS XP: " + xp + (rank >= MAX_RANK ? " (maximum rank)" : " (" + next + " until " + getRankName(rank + 1, enclave) + ")"), null);
        sendSystemMessage(player, "FRS tokens: " + getTokens(player), null);
        sendSystemMessage(player, "This week: " + weeklyXp + "/" + WEEKLY_XP_CAP + " XP, " + weeklyTokens + "/" + WEEKLY_TOKEN_CAP + " tokens", null);
        sendSystemMessage(player, "Bounty: " + getBounty(player) + " credits", null);
        sendSystemMessage(player, "Visibility: " + (isVisibleToOtherPlayers(player) ? "visible to other players" : "hidden"), null);
    }
}
