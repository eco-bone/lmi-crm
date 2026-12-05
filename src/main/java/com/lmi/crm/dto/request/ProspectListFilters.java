package com.lmi.crm.dto.request;

import com.lmi.crm.enums.ClassificationType;
import com.lmi.crm.enums.ProspectProgramType;
import com.lmi.crm.enums.ProspectStatus;

/**
 * Optional filters and sort order for prospect/client listings. Every filter is optional;
 * null means "don't filter on this". Results are sorted by createdAt (newest first unless ascending).
 */
public record ProspectListFilters(
        String city,
        ProspectStatus status,
        ProspectProgramType programType,
        ClassificationType classificationType,
        Integer licenseeId,
        boolean ascending) {

    public static ProspectListFilters none() {
        return new ProspectListFilters(null, null, null, null, null, false);
    }
}
