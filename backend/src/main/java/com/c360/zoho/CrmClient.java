package com.c360.zoho;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The only place that knows how to talk to a CRM. The engine and the auto-mapper depend on this
 * interface, so other CRMs (Salesforce, Dynamics) can be added as further implementations.
 */
public interface CrmClient {
    // records
    Optional<Map<String, Object>> getRecord(String module, String id, String fields);
    List<Map<String, Object>> related(String module, String id, String relatedList, String fields);
    /** Records of a module whose lookup field points at the given record id (used when there is no related list). */
    List<Map<String, Object>> byLookup(String module, String lookupField, String id, String fields, int limit);

    // metadata, used by the auto-mapper
    List<Map<String, Object>> modules();
    List<Map<String, Object>> fields(String module);
    List<Map<String, Object>> relatedLists(String module);
}
