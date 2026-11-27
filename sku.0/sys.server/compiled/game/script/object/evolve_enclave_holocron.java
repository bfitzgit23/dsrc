package script.object;

import script.*;
import script.library.*;

/**
 * Light or Dark Enclave holocron.  The first use enrols the Jedi in the chosen
 * enclave of the Force Ranking System.  If the character is already ranked, a
 * use shows the FRS status and a second use within one minute resigns, which
 * is Evolve's /resignFromFRS.
 */
public class evolve_enclave_holocron extends script.base_script
{
    public evolve_enclave_holocron()
    {
    }

    public static final string_id SID_USE = new string_id("ui_radial", "item_use");
    public static final String VAR_RESIGN_CONFIRM = "evolve.frs.resignConfirm";
    public static final int RESIGN_CONFIRM_SECONDS = 60;

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (frs_evolve.isEnabled())
        {
            mi.addRootMenu(menu_info_types.ITEM_USE, SID_USE);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE)
        {
            return SCRIPT_CONTINUE;
        }
        if (!frs_evolve.isEnabled())
        {
            sendSystemMessage(player, "The Force Ranking System is not enabled on this server.", null);
            return SCRIPT_CONTINUE;
        }
        if (getContainedBy(self) != utils.getInventoryContainer(player))
        {
            return SCRIPT_CONTINUE;
        }
        if (!frs_evolve.isForceRanked(player))
        {
            int enclave = hasObjVar(self, "evolve.enclave") ? getIntObjVar(self, "evolve.enclave") : frs_evolve.ENCLAVE_NONE;
            frs_evolve.joinEnclave(player, enclave);
            return SCRIPT_CONTINUE;
        }
        int now = getGameTime();
        if (utils.hasScriptVar(player, VAR_RESIGN_CONFIRM))
        {
            int expires = utils.getIntScriptVar(player, VAR_RESIGN_CONFIRM);
            utils.removeScriptVar(player, VAR_RESIGN_CONFIRM);
            if (now <= expires)
            {
                frs_evolve.resign(player);
                return SCRIPT_CONTINUE;
            }
        }
        utils.setScriptVar(player, VAR_RESIGN_CONFIRM, now + RESIGN_CONFIRM_SECONDS);
        frs_evolve.sendStatus(player);
        sendSystemMessage(player, "Use the holocron again within one minute to resign from the Force Ranking System.", null);
        return SCRIPT_CONTINUE;
    }
}
