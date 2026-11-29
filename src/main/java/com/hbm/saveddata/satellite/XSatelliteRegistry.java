package com.hbm.saveddata.satellite;

import com.hbm.inventory.RecipesCommon.ComparableStack;
import com.hbm.items.NtmItems;
import com.hbm.items.special.SatelliteItem.SatType;
import com.hbm.saveddata.SatelliteSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class XSatelliteRegistry {

    /** Upstream XSatelliteRegistry.java:17,23-36: the satellite ID is a fixed table position, saved as "sat_id_" + i. */
    private static final Map<Integer, Class<? extends SatelliteBase>> SATELLITES = new TreeMap<>();
    private static final Map<Integer, Class<? extends SatelliteBase>> SATELLITES_VIEW = Collections.unmodifiableMap(SATELLITES);
    public static final Map<ComparableStack, Class<? extends SatelliteBase>> itemToClass = new HashMap<>();

    public static void register() {

        registerSatellite(0, SatelliteMapper.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.SPY));
        registerSatellite(1, SatelliteScanner.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.SCANNER));
        registerSatellite(2, SatelliteRadar.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.RADAR));
        registerSatellite(3, SatelliteDeathRay.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.DEATH_RAY));
        registerSatellite(4, SatelliteResonator.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.XENIUM_RESONATOR));
        registerSatellite(5, SatelliteRelay.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.RELAY));
        // IDs 6 and 7 (the miner satellites), 11, 12 and 13 are upstream's and stay free for the unported satellites
        registerSatellite(8, SatelliteHorizons.class, NtmItems.SAT_GERALD.get());
        registerSatellite(9, SatellitePrecisionLaser.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.PRECISION_LASER));
        registerSatellite(10, SatelliteDetector.class, new ComparableStack(NtmItems.SATELLITE.get(), 1, SatType.DETECTOR));

    }

    /** The registered satellite classes by ID, in ascending ID order. */
    public static Map<Integer, Class<? extends SatelliteBase>> getSatellites() {
        return SATELLITES_VIEW;
    }

    /**
     * Register satellite.
     * @param id - Satellite ID, saved with the satellite
     * @param sat - Satellite class
     * @param item - Satellite item (which will be placed in a rocket)
     */
    public static void registerSatellite(int id, Class<? extends SatelliteBase> sat, Item item) {
        registerSatellite(id, sat, new ComparableStack(item));
    }

    public static void registerSatellite(int id, Class<? extends SatelliteBase> sat, ComparableStack item) {
        if(SATELLITES.containsKey(id)) throw new IllegalStateException("Duplicate satellite ID " + id);
        if(SATELLITES.containsValue(sat)) throw new IllegalStateException("Satellite " + sat.getSimpleName() + " is registered twice");
        SATELLITES.put(id, sat);
        itemToClass.put(item, sat);
    }

    public static int getId(Class<? extends SatelliteBase> sat) {
        for(Map.Entry<Integer, Class<? extends SatelliteBase>> entry : SATELLITES.entrySet()) {
            if(entry.getValue() == sat) return entry.getKey();
        }
        return -1;
    }

    /**
     * Upstream XSatelliteRegistry.java:82-100: an occupied frequency keeps its satellite and receives the item as a delivered part;
     * otherwise the item's satellite, if it has one, is put into orbit.
     */
    public static void orbit(ServerLevel level, ItemStack stack, int freq, double x, double y, double z) {
        if(level.isClientSide) return;

        SatelliteSavedData data = SatelliteSavedData.getData(level);
        SatelliteBase existing = data.getSatFromFreq(freq);

        if(existing != null) {
            existing.onPartDelivered(level, stack);

        } else {

            SatelliteBase sat = createFromItem(stack);

            if(sat != null) {
                data.sats.put(freq, sat);
                sat.onOrbit(level, x, y, z);
                data.setDirty();
            }
        }
    }

    /** The mining satellite items, whose satellites (upstream IDs 6 and 7) are not ported, so NEO does not put them into orbit. */
    public static boolean isUnportedSatellite(ItemStack stack) {
        if(!stack.is(NtmItems.SATELLITE.get())) return false;
        int meta = new ComparableStack(stack).meta;
        return meta == SatType.MINER_ASTRO.ordinal() || meta == SatType.MINER_LUNAR.ordinal();
    }

    public static SatelliteBase createFromId(int i) {
        try {
            return SATELLITES.get(i).newInstance();
        } catch(Exception e) { }
        return null;
    }

    public static SatelliteBase createFromItem(ItemStack stack) {
        try {
            return itemToClass.get(new ComparableStack(stack).makeSingular()).newInstance();
        } catch(Exception e) { }
        return null;
    }
}
