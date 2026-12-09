package com.c360.setup;

import java.util.List;
import java.util.Map;

/** A CRM org's structure, reduced to what the auto-mapper needs. No record data. */
public record OrgSchema(List<ModuleMeta> modules) {

    public record ModuleMeta(String apiName, String label, List<FieldMeta> fields,
                             Map<String, String> relatedLists) {   // related module api name -> related list api name
        public boolean has(String field) { return fields.stream().anyMatch(f -> f.apiName().equals(field)); }
    }

    public record FieldMeta(String apiName, String label, String dataType, String lookupModule,
                            List<String> picklistValues, boolean masked, boolean aiAllowed) {
        public String words() { return (apiName + " " + label).replace('_', ' ').toLowerCase(); }
    }

    public ModuleMeta module(String apiName) {
        return modules.stream().filter(m -> m.apiName().equals(apiName)).findFirst().orElse(null);
    }
}
