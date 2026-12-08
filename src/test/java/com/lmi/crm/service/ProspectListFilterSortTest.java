package com.lmi.crm.service;

import com.lmi.crm.dao.AlertRepository;
import com.lmi.crm.dao.ProspectLicenseeRepository;
import com.lmi.crm.dao.ProspectRepository;
import com.lmi.crm.dao.UserRepository;
import com.lmi.crm.dto.request.ProspectListFilters;
import com.lmi.crm.dto.response.ProspectResponse;
import com.lmi.crm.dto.response.ProspectsPageResponse;
import com.lmi.crm.entity.Prospect;
import com.lmi.crm.entity.ProspectLicensee;
import com.lmi.crm.entity.User;
import com.lmi.crm.enums.ClassificationType;
import com.lmi.crm.enums.ProspectProgramType;
import com.lmi.crm.enums.ProspectStatus;
import com.lmi.crm.enums.ProspectType;
import com.lmi.crm.enums.UserRole;
import com.lmi.crm.mapper.ProspectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProspectListFilterSortTest {

    @Mock ProspectRepository prospectRepository;
    @Mock ProspectLicenseeRepository prospectLicenseeRepository;
    @Mock UserRepository userRepository;
    @Mock AlertRepository alertRepository;
    @Spy ProspectMapper prospectMapper = new ProspectMapper();
    @InjectMocks ProspectServiceImpl service;

    private static final int SUPER_ADMIN = 1;
    private static final int ADMIN = 2;
    private static final int LICENSEE_A = 11;

    private Prospect prospect(int id, String city, ProspectStatus status, ProspectProgramType program,
                              ClassificationType cls, LocalDateTime createdAt) {
        Prospect p = new Prospect();
        p.setId(id);
        p.setCompanyName("Co" + id);
        p.setCity(city);
        p.setStatus(status);
        p.setProgramType(program);
        p.setClassificationType(cls);
        p.setType(ProspectType.PROSPECT);
        p.setCreatedAt(createdAt);
        p.setDeletionStatus(false);
        return p;
    }

    private ProspectLicensee link(int prospectId, int licenseeId) {
        ProspectLicensee pl = new ProspectLicensee();
        pl.setProspectId(prospectId);
        pl.setLicenseeId(licenseeId);
        pl.setIsPrimary(true);
        return pl;
    }

    private void user(int id, UserRole role) {
        User u = new User();
        u.setId(id);
        u.setRole(role);
        when(userRepository.findById(id)).thenReturn(Optional.of(u));
    }

    @BeforeEach
    void setUp() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 10, 0);
        List<Prospect> all = List.of(
                prospect(1, "Delhi",  ProspectStatus.PROTECTED,   ProspectProgramType.LI, ClassificationType.AAA, t.plusDays(1)),
                prospect(2, "Mumbai", ProspectStatus.UNPROTECTED, ProspectProgramType.SI, ClassificationType.AA,  t.plusDays(3)),
                prospect(3, "delhi ", ProspectStatus.PROVISIONAL, ProspectProgramType.LI, ClassificationType.AAA, t.plusDays(2)),
                prospect(4, "Pune",   ProspectStatus.PROTECTED,   ProspectProgramType.SHC, ClassificationType.B,  null));
        when(prospectRepository.findByDeletionStatusFalseAndType(ProspectType.PROSPECT)).thenReturn(all);
        when(prospectLicenseeRepository.findByProspectIdInAndIsPrimaryTrue(anyList()))
                .thenReturn(List.of(link(1, LICENSEE_A), link(3, LICENSEE_A), link(2, 12), link(4, 12)));
        when(prospectLicenseeRepository.findByLicenseeId(LICENSEE_A))
                .thenReturn(List.of(link(1, LICENSEE_A), link(3, LICENSEE_A)));
        when(userRepository.findAllById(any())).thenReturn(List.of());
        user(SUPER_ADMIN, UserRole.SUPER_ADMIN);
        user(ADMIN, UserRole.ADMIN);
    }

    private ProspectsPageResponse list(int requester, ProspectListFilters f, int page, int limit) {
        return (ProspectsPageResponse) service.getProspects(requester, true, ProspectType.PROSPECT, null, f, page, limit);
    }

    private List<Integer> ids(ProspectsPageResponse r) {
        return r.getProspects().getContent().stream().map(ProspectResponse::getId).toList();
    }

    private ProspectListFilters filters(String city, ProspectStatus s, ProspectProgramType p, ClassificationType c, Integer lic, boolean asc) {
        return new ProspectListFilters(city, s, p, c, lic, asc);
    }

    @Test
    void defaultsToNewestFirstWithMissingDatesLast() {
        assertEquals(List.of(2, 3, 1, 4), ids(list(ADMIN, ProspectListFilters.none(), 0, 10)));
    }

    @Test
    void ascendingPutsOldestFirstWithMissingDatesLast() {
        assertEquals(List.of(1, 3, 2, 4), ids(list(ADMIN, filters(null, null, null, null, null, true), 0, 10)));
    }

    @Test
    void cityFilterIgnoresCaseAndSurroundingSpaces() {
        assertEquals(List.of(3, 1), ids(list(ADMIN, filters(" DELHI", null, null, null, null, false), 0, 10)));
    }

    @Test
    void statusProgramAndClassificationFiltersCombine() {
        assertEquals(List.of(1), ids(list(ADMIN, filters(null, ProspectStatus.PROTECTED, ProspectProgramType.LI, ClassificationType.AAA, null, false), 0, 10)));
        assertEquals(List.of(2), ids(list(ADMIN, filters(null, null, null, ClassificationType.AA, null, false), 0, 10)));
    }

    @Test
    void paginationTotalsReflectFiltersButSummaryCountsDoNot() {
        ProspectsPageResponse r = list(ADMIN, filters(null, null, ProspectProgramType.LI, null, null, false), 0, 1);
        assertEquals(List.of(3), ids(r));
        assertEquals(2, r.getProspects().getTotalElements());
        assertEquals(2, r.getProspects().getTotalPages());
        assertEquals(4, r.getOverallTotal());
        assertEquals(4, r.getProspectCount());
    }

    @Test
    void superAdminCanFilterByLicenseeId() {
        assertEquals(List.of(3, 1), ids(list(SUPER_ADMIN, filters(null, null, null, null, LICENSEE_A, false), 0, 10)));
    }

    @Test
    void adminCannotFilterByLicensee() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> list(ADMIN, filters(null, null, null, null, LICENSEE_A, false), 0, 10));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void licenseeCannotFilterByLicensee() {
        user(LICENSEE_A, UserRole.LICENSEE);
        assertThrows(ResponseStatusException.class,
                () -> list(LICENSEE_A, filters(null, null, null, null, 12, false), 0, 10));
    }

    @Test
    void citiesAreMergedByCaseAndSpacesUsingTheMostCommonSpelling() {
        when(prospectRepository.findCitiesByType(ProspectType.CLIENT))
                .thenReturn(List.of("Mumbai", "mumbai ", "Mumbai", " pune", "Delhi", "  ", "Pune"));
        assertEquals(List.of("Delhi", "Mumbai", "Pune"), service.getProspectCities(ProspectType.CLIENT));
    }

    @Test
    void citiesWithoutTypeCoverAllRecords() {
        when(prospectRepository.findCities()).thenReturn(List.of("BLR", "Bangalore"));
        assertEquals(List.of("Bangalore", "BLR"), service.getProspectCities(null));
    }
}
