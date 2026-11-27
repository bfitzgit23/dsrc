package script.library;

import script.obj_id;

/**
 * SWG Ghosts CU Jedi unlock.
 *
 * Village half: entering the Force Sensitive village and beginning the
 * village elder questline makes the character Force Sensitive and grants
 * all sixteen Force Sensitive branches at full training.
 *
 * Profession half: training the master box of any standard profession
 * (the box that awards that profession's master badge) converts the Force
 * Sensitive character into a Jedi Padawan.
 */
public class force_unlock extends script.base_script
{
    public force_unlock()
    {
    }

    public static final String VILLAGE_ELDER_QUEST = "fs_village_elder";
    public static final String PROFESSION_PREFIX = "class_";
    public static final String PROFESSION_MASTER_SUFFIX = "_phase4_master";
    public static final String JEDI_PROFESSION = "forcesensitive";

    public static final String[] FS_TREE_NOVICES =
    {
        "force_sensitive_combat_prowess_novice",
        "force_sensitive_enhanced_reflexes_novice",
        "force_sensitive_crafting_mastery_novice",
        "force_sensitive_heightened_senses_novice"
    };

    public static final String[] FS_BRANCHES =
    {
        "force_sensitive_combat_prowess_ranged_accuracy",
        "force_sensitive_combat_prowess_ranged_speed",
        "force_sensitive_combat_prowess_melee_accuracy",
        "force_sensitive_combat_prowess_melee_speed",
        "force_sensitive_enhanced_reflexes_ranged_defense",
        "force_sensitive_enhanced_reflexes_melee_defense",
        "force_sensitive_enhanced_reflexes_vehicle_control",
        "force_sensitive_enhanced_reflexes_survival",
        "force_sensitive_crafting_mastery_experimentation",
        "force_sensitive_crafting_mastery_assembly",
        "force_sensitive_crafting_mastery_repair",
        "force_sensitive_crafting_mastery_technique",
        "force_sensitive_heightened_senses_healing",
        "force_sensitive_heightened_senses_surveying",
        "force_sensitive_heightened_senses_persuasion",
        "force_sensitive_heightened_senses_luck"
    };

    public static final String[] FS_TREE_MASTERS =
    {
        "force_sensitive_combat_prowess_master",
        "force_sensitive_enhanced_reflexes_master",
        "force_sensitive_crafting_mastery_master",
        "force_sensitive_heightened_senses_master"
    };

    /**
     * Standard profession master boxes on this server.  These are the boxes
     * that award the profession's master badge; Jedi and Force Sensitive
     * trees are deliberately absent.
     */
    public static final String[] STANDARD_PROFESSION_MASTERS =
    {
        "combat_bountyhunter_master",
        "combat_commando_master",
        "combat_smuggler_master",
        "combat_brawler_master",
        "combat_marksman_master",
        "combat_rifleman_master",
        "combat_pistol_master",
        "combat_carbine_master",
        "combat_unarmed_master",
        "combat_1hsword_master",
        "combat_2hsword_master",
        "combat_polearm_master",
        "science_medic_master",
        "science_doctor_master",
        "science_combatmedic_master",
        "social_entertainer_master",
        "social_dancer_master",
        "social_musician_master",
        "social_imagedesigner_master",
        "social_politician_master",
        "outdoors_scout_master",
        "outdoors_ranger_master",
        "outdoors_creaturehandler_master",
        "outdoors_bio_engineer_master",
        "outdoors_squadleader_master",
        "crafting_artisan_master",
        "crafting_armorsmith_master",
        "crafting_weaponsmith_master",
        "crafting_chef_master",
        "crafting_tailor_master",
        "crafting_architect_master",
        "crafting_droidengineer_master",
        "crafting_shipwright_master",
        "crafting_merchant_master"
    };

    public static boolean isStandardProfessionMaster(String skillName)
    {
        if (skillName == null)
        {
            return false;
        }
        for (String master : STANDARD_PROFESSION_MASTERS)
        {
            if (master.equals(skillName))
            {
                return true;
            }
        }
        if (!skillName.startsWith(PROFESSION_PREFIX) || !skillName.endsWith(PROFESSION_MASTER_SUFFIX))
        {
            return false;
        }
        String profession = skillName.substring(PROFESSION_PREFIX.length(), skillName.length() - PROFESSION_MASTER_SUFFIX.length());
        return !profession.equals(JEDI_PROFESSION);
    }

    public static boolean hasStandardProfessionMaster(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player))
        {
            return false;
        }
        String[] skills = getSkillListingForPlayer(player);
        if (skills == null)
        {
            return false;
        }
        for (String skill : skills)
        {
            if (isStandardProfessionMaster(skill))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Starts the village elder questline and grants the village half of the
     * unlock. Safe to call every time the elder is spoken to.
     */
    public static void beginVillagePath(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player) || getJediState(player) >= JEDI_STATE_JEDI)
        {
            return;
        }
        if (jedi_path_evolve.isEnabled())
        {
            sendSystemMessage(player, "The Force Sensitive village no longer opens the path. Your trial is the Path of the Jedi: earn the badges, complete the Jedi collections, defeat the heroics, visit the shrines and recover the relics.", null);
            return;
        }
        if (!quests.isActive(VILLAGE_ELDER_QUEST, player) && !quests.isComplete(VILLAGE_ELDER_QUEST, player))
        {
            quests.activate(VILLAGE_ELDER_QUEST, player, null);
        }
        grantVillageForceSensitivity(player);
    }

    public static boolean grantVillageForceSensitivity(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player) || getJediState(player) >= JEDI_STATE_JEDI)
        {
            return false;
        }
        boolean awakened = getJediState(player) < JEDI_STATE_FORCE_SENSITIVE;
        setJediState(player, JEDI_STATE_FORCE_SENSITIVE);
        setObjVar(player, fs_quests.VAR_VILLAGE_ELIGIBLE, 1);
        grantSkill(player, "force_title_jedi_novice");
        for (String novice : FS_TREE_NOVICES)
        {
            grantSkill(player, novice);
        }
        for (String branch : FS_BRANCHES)
        {
            for (int tier = 1; tier <= 4; ++tier)
            {
                grantSkill(player, branch + "_0" + tier);
            }
        }
        for (String master : FS_TREE_MASTERS)
        {
            grantSkill(player, master);
        }
        setObjVar(player, fs_quests.VAR_BRANCHES_UNLOCKED, 0xFFFF);
        if (awakened)
        {
            sendSystemMessage(player, "You have entered the Force Sensitive village. The Force awakens in you, and all sixteen Force Sensitive branches are now yours.", null);
            CustomerServiceLog("force_unlock", "%TU entered the Force Sensitive village and was granted all sixteen Force Sensitive branches.", player, null);
        }
        return true;
    }

    /**
     * Converts a Force Sensitive character who has mastered a standard
     * profession. Pass the newly granted skill name, or null to rescan the
     * whole skill list (used on login).
     */
    public static boolean checkProfessionMaster(obj_id player, String skillName) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player))
        {
            return false;
        }
        if (getJediState(player) < JEDI_STATE_FORCE_SENSITIVE || getJediState(player) >= JEDI_STATE_JEDI)
        {
            return false;
        }
        if (jedi_path_evolve.isEnabled())
        {
            return false;
        }
        if (skillName != null && !isStandardProfessionMaster(skillName))
        {
            return false;
        }
        if (skillName == null && !hasStandardProfessionMaster(player))
        {
            return false;
        }
        return convertToJedi(player);
    }

    public static boolean convertToJedi(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player) || getJediState(player) >= JEDI_STATE_JEDI)
        {
            return false;
        }
        setJediState(player, JEDI_STATE_JEDI);
        setMaxForcePower(player, 10);
        setForcePowerRegenRate(player, 1);
        grantSkill(player, "force_title_jedi_novice");
        grantSkill(player, "force_title_jedi_rank_01");
        grantSkill(player, "force_title_jedi_rank_02");
        sendSystemMessage(player, "You have mastered your profession. The Force is with you - you are now a Jedi Padawan.", null);
        CustomerServiceLog("force_unlock", "%TU mastered a standard profession and was converted to a Jedi Padawan.", player, null);
        return true;
    }
}
