package br.com.mineflux.core.qa;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
/** 0.53 fixed read-only QA framing allowlist. Do not parse client positions or use manual rows for teleport.
 * MINE rows have local slot X, not a world coordinate. TRIAL rows require normal live session.
 * All other coordinates are absolute in their own dimension, feet centered in a block.
 * Teleportable VIEW is not an authorization: server must validate permissions, loaded geometry,
 * current layout, collision, hazard, progression/leases, and refuse when any check fails. */
public final class QaViews {
    private QaViews(){}
    public enum Zone { HUB, MINE, SANCTUARY, TRIAL, MANUAL }
    public record View(String id, Zone zone, int mine, int stage, boolean manual,
                       double x, double y, double z, float yaw, float pitch) {
        public String labelKey(){return "qa.mineflux.point."+id;}
        public String objectiveKey(){return "qa.mineflux.objective."+id;}
        public String zoneKey(){return "qa.mineflux.zone."+zone.name().toLowerCase(Locale.ROOT);}
    }
    private static final List<View> POINTS=List.of(
        new View("nexus_arrival",Zone.HUB,0,0,false,0.5,65.0,33.5,-180.0000f,-19.0267f),
        new View("nexus_panorama",Zone.HUB,0,0,false,21.5,97.0,-111.5,10.6197f,4.8256f),
        new View("nexus_tree",Zone.HUB,0,0,false,26.5,65.0,-5.5,-149.0362f,-48.9248f),
        new View("nexus_tree_orbit",Zone.HUB,0,0,false,26.5,65.0,-7.5,-143.1301f,-41.6051f),
        new View("nexus_market",Zone.HUB,0,0,false,43.5,65.0,44.5,-180.0000f,-30.8700f),
        new View("nexus_market_services",Zone.HUB,0,0,false,39.5,65.0,38.5,79.6952f,0.6149f),
        new View("nexus_archive",Zone.HUB,0,0,false,-21.5,66.0,8.5,90.0000f,-8.2652f),
        new View("nexus_card_gallery",Zone.HUB,0,0,false,-36.5,66.0,8.5,24.7751f,-5.5054f),
        new View("nexus_workshop",Zone.HUB,0,0,false,-73.5,66.0,0.5,71.5651f,-25.7255f),
        new View("nexus_aurora_tools",Zone.HUB,0,0,false,-97.5,66.0,0.5,90.0000f,5.0616f),
        new View("nexus_portals",Zone.HUB,0,0,false,82.5,65.0,0.5,-180.0000f,-14.0562f),
        new View("nexus_evolution",Zone.HUB,0,0,false,65.5,65.0,-60.5,-135.0000f,1.6201f),
        new View("portal_iron",Zone.HUB,1,0,false,70.5,65.0,-3.5,-180.0000f,-14.8125f),
        new View("mine_iron_deck",Zone.MINE,1,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_iron_gallery",Zone.MINE,1,2,true,-9.5,59.0,5.5,174.2894f,3.5302f),
        new View("portal_crystal",Zone.HUB,2,0,false,82.5,65.0,-3.5,-180.0000f,-14.8125f),
        new View("mine_crystal_deck",Zone.MINE,2,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_crystal_gallery",Zone.MINE,2,2,true,10.5,57.0,2.5,-180.0000f,2.7305f),
        new View("portal_magma",Zone.HUB,3,0,false,94.5,65.0,-3.5,-180.0000f,-14.8125f),
        new View("mine_magma_deck",Zone.MINE,3,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_magma_gallery",Zone.MINE,3,2,true,-11.5,59.0,4.5,174.2894f,3.5302f),
        new View("portal_glacial",Zone.HUB,4,0,false,106.5,65.0,-3.5,-180.0000f,-14.8125f),
        new View("mine_glacial_deck",Zone.MINE,4,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_glacial_gallery",Zone.MINE,4,2,true,-3.5,60.0,-8.5,-102.5288f,3.8473f),
        new View("portal_radioactive",Zone.HUB,5,0,false,70.5,65.0,4.5,-0.0000f,-14.8125f),
        new View("mine_radioactive_deck",Zone.MINE,5,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_radioactive_gallery",Zone.MINE,5,2,true,12.5,58.0,4.5,-180.0000f,3.5478f),
        new View("portal_abyssal",Zone.HUB,6,0,false,82.5,65.0,4.5,-0.0000f,-14.8125f),
        new View("mine_abyssal_deck",Zone.MINE,6,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_abyssal_gallery",Zone.MINE,6,2,true,-9.5,55.0,9.5,173.6598f,3.9168f),
        new View("portal_cosmic",Zone.HUB,7,0,false,94.5,65.0,4.5,-0.0000f,-14.8125f),
        new View("mine_cosmic_deck",Zone.MINE,7,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_cosmic_gallery",Zone.MINE,7,2,true,8.5,56.0,-9.5,97.1250f,4.3975f),
        new View("portal_flux",Zone.HUB,8,0,false,106.5,65.0,4.5,-0.0000f,-14.8125f),
        new View("mine_flux_deck",Zone.MINE,8,1,true,0.5,65.0,10.5,-180.0000f,-18.6753f),
        new View("mine_flux_gallery",Zone.MINE,8,2,true,10.5,57.0,5.5,-180.0000f,3.2260f),
        new View("sanctuary_arrival",Zone.SANCTUARY,0,0,false,0.5,65.0,49.5,-180.0000f,-1.0289f),
        new View("sanctuary_altar",Zone.SANCTUARY,0,0,false,0.5,65.0,6.5,-180.0000f,-8.3439f),
        new View("sanctuary_arena",Zone.SANCTUARY,0,0,false,0.5,65.0,-43.5,-180.0000f,-5.0291f),
        new View("sanctuary_power",Zone.SANCTUARY,0,0,false,-24.5,65.0,-12.5,90.0000f,0.1042f),
        new View("sanctuary_space",Zone.SANCTUARY,0,0,false,25.5,65.0,-14.5,-90.0000f,0.1042f),
        new View("sanctuary_reality",Zone.SANCTUARY,0,0,false,22.5,65.0,11.5,-90.0000f,0.1042f),
        new View("sanctuary_soul",Zone.SANCTUARY,0,0,false,-21.5,65.0,13.5,90.0000f,0.1042f),
        new View("sanctuary_time",Zone.SANCTUARY,0,0,false,-14.5,65.0,29.5,-0.0000f,0.1042f),
        new View("sanctuary_mind",Zone.SANCTUARY,0,0,false,16.5,65.0,29.5,-0.0000f,0.1042f),
        new View("trial_entry",Zone.TRIAL,0,0,true,15.5,65.0,4.5,-0.0000f,20.4723f),
        new View("trial_network",Zone.TRIAL,0,0,true,15.5,65.0,23.5,-0.0000f,0.8594f),
        new View("trial_escape",Zone.TRIAL,0,0,true,15.5,65.0,41.5,-0.0000f,0.8594f),
        new View("hud_progress",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("hud_cards",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("gauntlet",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("stone_effects",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("guardians",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("mining_loop",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("duo",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("updater",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("sanctuary_titan_front",Zone.SANCTUARY,0,0,false,0.5,65.0,12.5,176.5907f,-23.5487f),
        new View("sanctuary_titan_threequarter",Zone.SANCTUARY,0,0,false,5.5,65.0,10.5,149.6888f,-24.4288f),
        new View("snap_first",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("snap_third",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("snap_impact",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("snap_reduced",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("titan_cycle",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("titan_projection_local",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("titan_reduced",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_arming",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_guard_bulwark",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_guard_lock",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_guard_mirror",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_guard_hunt",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_guard_track",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_exit_breach",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_exit_anchor",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_exit_relay",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_synergy_collapse",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_synergy_paradox",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_synergy_legion",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_synergy_rupture",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_resolution",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f),
        new View("ascension_accessibility",Zone.MANUAL,0,0,true,0.0,0.0,0.0,0.0000f,0.0000f)
    );
    public static List<View> all(){return POINTS;}
    public static Optional<View> find(String id){
        if(id==null)return Optional.empty();
        return POINTS.stream().filter(v->v.id().equals(id)).findFirst();
    }
}
