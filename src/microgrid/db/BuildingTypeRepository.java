package microgrid.db;

import java.util.List;

import microgrid.loads.BuildingType;

/** REPOSITORY for the "building_types" lookup table. */
public interface BuildingTypeRepository {

    /** Inserts new types and updates existing ones, in ONE transaction. */
    void saveAll(List<BuildingType> types);

    /** All types, most important first. */
    List<BuildingType> findAll();
}
