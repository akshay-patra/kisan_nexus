package com.kisannexus.matching;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerConnection;
import com.kisannexus.buyers.BuyerConnectionRepository;
import com.kisannexus.buyers.BuyerInquiry;
import com.kisannexus.buyers.BuyerInquiryRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.dto.FarmerStage6Dtos.*;
import com.kisannexus.matching.MatchExplanationService.EvaluatedMatch;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class SupplyMatchingService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final SupplyRepository supplyRepository;
    private final RequirementRepository requirementRepository;
    private final MatchRepository matchRepository;
    private final BuyerConnectionRepository connectionRepository;
    private final BuyerInquiryRepository inquiryRepository;
    private final AuditLogRepository auditLogRepository;
    private final MatchExplanationService explanationService;
    private final SmartMatchingProperties props;
    private final ObjectMapper objectMapper;

    public SupplyMatchingService(
            SupplyRepository supplyRepository,
            RequirementRepository requirementRepository,
            MatchRepository matchRepository,
            BuyerConnectionRepository connectionRepository,
            BuyerInquiryRepository inquiryRepository,
            AuditLogRepository auditLogRepository,
            MatchExplanationService explanationService,
            SmartMatchingProperties props,
            ObjectMapper objectMapper
    ) {
        this.supplyRepository = supplyRepository;
        this.requirementRepository = requirementRepository;
        this.matchRepository = matchRepository;
        this.connectionRepository = connectionRepository;
        this.inquiryRepository = inquiryRepository;
        this.auditLogRepository = auditLogRepository;
        this.explanationService = explanationService;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public List<Match> evaluateAndPersistFarmerMatches(Farmer farmer) {
        LocalDate today = LocalDate.now(IST);
        Instant now = Instant.now();

        for (Match existing : matchRepository.findDirectFarmerMatches(farmer.getId())) {
            if ((existing.getMatchStatus() == MatchStatus.SUGGESTED || existing.getMatchStatus() == MatchStatus.VIEWED)
                    && !isMatchActionable(existing, today, now)) {
                existing.setMatchStatus(MatchStatus.EXPIRED);
                matchRepository.save(existing);
            }
        }

        List<SupplyListing> supplies = supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream()
                .filter(s -> isSupplyEligibleForMatching(s, today))
                .toList();

        List<BuyerRequirement> openRequirements = requirementRepository.findAllWithProductAndBuyer()
                .stream()
                .filter(r -> isRequirementEligible(r, today))
                .toList();

        List<Match> persisted = new ArrayList<>();
        if (supplies.isEmpty() || openRequirements.isEmpty()) {
            return persisted;
        }

        Map<String, Integer> weights = configuredWeightsMap();
        String weightsJson = writeJsonQuietly(weights);

        for (SupplyListing supply : supplies) {
            for (BuyerRequirement req : openRequirements) {
                EvaluatedMatch evaluated = explanationService.evaluate(supply, req, today);
                // Persist same-product candidate matches so incompatible quantities/prices/dates still show honest explanation without cross-crop noise
                if (!evaluated.sameProduct()) {
                    continue;
                }
                Match match = matchRepository
                        .findByRequirementIdAndSupplyListingId(req.getId(), supply.getId())
                        .orElseGet(Match::new);
                match.setRequirement(req);
                match.setSupplyListing(supply);
                match.setMatchedQuantity(evaluated.matchedQuantity());
                match.setUnit(evaluated.matchedUnit());
                match.setScore(evaluated.score());
                match.setMatchTier(evaluated.tier());
                match.setScoreBreakdownJson(writeJsonQuietly(evaluated.factors()));
                match.setMissingFieldsJson(writeJsonQuietly(evaluated.missingFields()));
                match.setRecommendedActionsJson(writeJsonQuietly(evaluated.recommendedNextActions()));
                match.setCriteriaWeightsJson(weightsJson);
                match.setExplanation(evaluated.summary());
                if (req.getExpiresAt() != null) {
                    match.setExpiresAt(req.getExpiresAt().atTime(23, 59, 59).atZone(IST).toInstant());
                } else {
                    match.setExpiresAt(req.getRequiredBy().atTime(23, 59, 59).atZone(IST).toInstant());
                }
                if (match.getMatchStatus() == null) {
                    match.setMatchStatus(MatchStatus.SUGGESTED);
                }
                persisted.add(matchRepository.save(match));
            }
        }

        if (!persisted.isEmpty()) {
            AuditLog log = new AuditLog();
            log.setActorUser(farmer.getRoleAccount().getUser());
            log.setAction("FARMER_MATCHES_EVALUATED");
            log.setEntityType("FARMER");
            log.setEntityId(farmer.getId());
            log.setMetadataJson("{\"evaluatedPairs\":" + persisted.size() + "}");
            auditLogRepository.save(log);
        }

        return persisted;
    }

    @Transactional(readOnly = true)
    public SmartMatchingDashboardResponse getDashboard(
            Farmer farmer,
            String cropFilter,
            String locationFilter,
            String tierFilter,
            BigDecimal minQuantityFilter
    ) {
        LocalDate today = LocalDate.now(IST);
        List<SupplyListing> allSupplies = supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        long eligibleSupplyCount = allSupplies.stream().filter(s -> isSupplyEligibleForMatching(s, today)).count();
        List<BuyerRequirement> openRequirements = requirementRepository.findAllWithProductAndBuyer()
                .stream()
                .filter(r -> isRequirementEligible(r, today))
                .toList();

        List<Match> storedMatches = matchRepository.findDirectFarmerMatches(farmer.getId());
        Map<Long, String> connectionByBuyer = mapConnectionStatuses(farmer.getId());
        Map<String, Long> inquiryByPair = mapActiveInquiries(farmer.getId());

        List<SmartMatchDto> dtos = new ArrayList<>();
        for (Match m : storedMatches) {
            SupplyListing s = m.getSupplyListing();
            BuyerRequirement r = m.getRequirement();
            if (s == null || r == null) continue;
            if (!isSupplyEligibleForMatching(s, today) || !isRequirementEligible(r, today)) continue;
            dtos.add(toDto(m, today, connectionByBuyer, inquiryByPair));
        }

        dtos.sort(Comparator.comparing((SmartMatchDto d) -> d.score()).reversed());

        int strong = (int) dtos.stream().filter(d -> d.matchTier() == MatchTier.STRONG_MATCH).count();
        int good = (int) dtos.stream().filter(d -> d.matchTier() == MatchTier.GOOD_MATCH).count();
        int partial = (int) dtos.stream().filter(d -> d.matchTier() == MatchTier.PARTIAL_MATCH).count();
        int notSuitable = (int) dtos.stream().filter(d -> d.matchTier() == MatchTier.NOT_SUITABLE).count();

        List<SmartMatchDto> filtered = dtos.stream().filter(d -> {
            if (hasText(cropFilter) && !d.cropName().toLowerCase(Locale.ROOT).contains(cropFilter.trim().toLowerCase(Locale.ROOT))) {
                return false;
            }
            if (hasText(locationFilter)) {
                String q = locationFilter.trim().toLowerCase(Locale.ROOT);
                String dl = d.requirementDeliveryLocation() == null ? "" : d.requirementDeliveryLocation().toLowerCase(Locale.ROOT);
                String sl = d.supplyLocation() == null ? "" : d.supplyLocation().toLowerCase(Locale.ROOT);
                if (!dl.contains(q) && !sl.contains(q)) return false;
            }
            if (hasText(tierFilter) && !"ALL".equalsIgnoreCase(tierFilter.trim())) {
                if (!d.matchTier().name().equalsIgnoreCase(tierFilter.trim())) return false;
            }
            if (minQuantityFilter != null && d.requirementQuantity().compareTo(minQuantityFilter) < 0) {
                return false;
            }
            return true;
        }).toList();

        List<MatchActivityDto> activity = dtos.stream()
                .sorted(Comparator.comparing((SmartMatchDto d) -> d.updatedAt(), Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(6)
                .map(d -> new MatchActivityDto(
                        d.matchId(),
                        d.cropName(),
                        d.buyerDisplayName(),
                        d.matchTier(),
                        d.score(),
                        d.updatedAt() != null ? d.updatedAt() : d.generatedAt()
                ))
                .toList();

        MatchingSummaryDto summary = new MatchingSummaryDto(
                strong + good + partial,
                strong,
                good,
                partial,
                notSuitable,
                (int) eligibleSupplyCount,
                openRequirements.size()
        );

        Map<String, Double> thresholds = new LinkedHashMap<>();
        thresholds.put("strongMin", props.getStrongThreshold());
        thresholds.put("goodMin", props.getGoodThreshold());
        thresholds.put("partialMin", props.getPartialThreshold());

        return new SmartMatchingDashboardResponse(
                summary,
                configuredWeightsMap(),
                thresholds,
                filtered,
                activity
        );
    }

    @Transactional
    public SmartMatchDto toLiveEvaluatedDto(Match m, LocalDate today, Map<Long, String> connectionByBuyer, Map<String, Long> inquiryByPair) {
        return toDto(m, today, connectionByBuyer, inquiryByPair);
    }

    public SmartMatchDto toDto(
            Match m,
            LocalDate today,
            Map<Long, String> connectionByBuyer,
            Map<String, Long> inquiryByPair
    ) {
        SupplyListing s = m.getSupplyListing();
        BuyerRequirement r = m.getRequirement();
        Buyer b = r.getBuyer();
        EvaluatedMatch live = explanationService.evaluate(s, r, today);

        List<MatchFactorResultDto> factors = readJsonList(
                m.getScoreBreakdownJson(), new TypeReference<>() {}, live.factors());
        List<String> missing = readJsonList(
                m.getMissingFieldsJson(), new TypeReference<>() {}, live.missingFields());
        List<String> actions = readJsonList(
                m.getRecommendedActionsJson(), new TypeReference<>() {}, live.recommendedNextActions());

        MatchTier tier = m.getMatchTier() != null ? m.getMatchTier() : live.tier();
        String buyerDisplay = resolveBuyerDisplayName(b);
        String connStatus = connectionByBuyer.getOrDefault(b.getId(), "NONE");
        Long existingInqId = inquiryByPair.get(s.getId() + ":" + r.getId());
        MatchStatus effectiveMatchStatus = ((m.getMatchStatus() == MatchStatus.SUGGESTED
                || m.getMatchStatus() == MatchStatus.VIEWED)
                && !isMatchActionable(m, today, Instant.now()))
                ? MatchStatus.EXPIRED
                : m.getMatchStatus();

        return new SmartMatchDto(
                m.getId(),
                r.getId(),
                s.getId(),
                s.getProduct().getName(),
                s.getCropVariety(),
                s.getUnreservedQuantity().max(BigDecimal.ZERO),
                s.getUnit(),
                s.getExpectedPricePerUnit(),
                s.getCurrency(),
                s.getQuality(),
                s.getLocation(),
                s.getVerificationStatus(),
                b.getId(),
                buyerDisplay,
                b.getBuyerType(),
                b.getVerificationStatus(),
                r.getRequestedQuantity(),
                r.getUnit(),
                r.getTargetPricePerUnit(),
                r.getCurrency(),
                r.getMinQuality(),
                r.getMaxQuality(),
                r.getDeliveryLocation() != null ? r.getDeliveryLocation() : b.getRegisteredLocation(),
                r.getRequiredBy(),
                r.getVarietyPreference(),
                r.getDeliveryOrPickupMode() != null ? r.getDeliveryOrPickupMode() : b.getDeliveryPreference(),
                m.getScore() != null ? m.getScore() : live.score(),
                tier,
                effectiveMatchStatus,
                factors,
                missing,
                actions,
                hasText(m.getExplanation()) ? m.getExplanation() : live.summary(),
                existingInqId,
                connStatus,
                m.getGeneratedAt(),
                m.getUpdatedAt()
        );
    }

    public boolean isSupplyEligibleForMatching(SupplyListing s, LocalDate today) {
        if (s == null || (s.getStatus() != SupplyStatus.AVAILABLE && s.getStatus() != SupplyStatus.PARTIALLY_ALLOCATED)) return false;
        if (s.getVerificationStatus() != SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                || s.getInspectionStatus() == InspectionStatus.FAILED) {
            return false;
        }
        if (s.getAvailableFrom() == null || s.getAvailableFrom().isAfter(today)) return false;
        if (s.getAvailableUntil() != null && s.getAvailableUntil().isBefore(today)) return false;
        return s.getUnreservedQuantity().compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isMatchActionable(Match m, LocalDate today, Instant now) {
        if (m == null) return false;
        if (m.getMatchStatus() == MatchStatus.EXPIRED || m.getMatchStatus() == MatchStatus.REJECTED) {
            return false;
        }
        if (m.getExpiresAt() != null && m.getExpiresAt().isBefore(now)) {
            return false;
        }
        return isSupplyEligibleForMatching(m.getSupplyListing(), today)
                && isRequirementEligible(m.getRequirement(), today);
    }

    public boolean isRequirementEligible(BuyerRequirement r, LocalDate today) {
        if (r == null) return false;
        if (r.getStatus() != RequirementStatus.OPEN && r.getStatus() != RequirementStatus.PARTIALLY_FULFILLED) {
            return false;
        }
        if (r.getRequiredBy() != null && r.getRequiredBy().isBefore(today)) return false;
        if (r.getExpiresAt() != null && r.getExpiresAt().isBefore(today)) return false;
        Buyer b = r.getBuyer();
        if (b == null || !Boolean.TRUE.equals(b.getProfilePublic())) return false;
        return b.getRoleAccount().getRoleStatus() == RoleStatus.ACTIVE
                && b.getRoleAccount().getUser().getIdentityStatus() == IdentityStatus.ACTIVE;
    }

    public Map<String, Integer> configuredWeightsMap() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("CROP", props.getCropWeight());
        map.put("QUANTITY", props.getQuantityWeight());
        map.put("LOCATION", props.getLocationWeight());
        map.put("PRICE", props.getPriceWeight());
        map.put("VARIETY", props.getVarietyWeight());
        map.put("QUALITY", props.getQualityWeight());
        map.put("AVAILABILITY", props.getAvailabilityWeight());
        return map;
    }

    public Map<Long, String> mapConnectionStatuses(Long farmerId) {
        Map<Long, String> map = new HashMap<>();
        for (BuyerConnection c : connectionRepository.findByFarmerIdWithBuyer(farmerId)) {
            map.put(c.getBuyer().getId(), c.getStatus().name());
        }
        return map;
    }

    public Map<String, Long> mapActiveInquiries(Long farmerId) {
        Map<String, Long> map = new HashMap<>();
        for (BuyerInquiry inq : inquiryRepository.findByFarmerIdWithDetails(farmerId)) {
            if (inq.getRequirement() != null && inq.getStatus() != InquiryStatus.WITHDRAWN) {
                map.putIfAbsent(inq.getSupplyListing().getId() + ":" + inq.getRequirement().getId(), inq.getId());
            }
        }
        return map;
    }

    public String resolveBuyerDisplayName(Buyer b) {
        if (hasText(b.getOrganizationName())) return b.getOrganizationName().trim();
        return b.getName();
    }

    private String writeJsonQuietly(Object val) {
        try {
            return objectMapper.writeValueAsString(val);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private <T> List<T> readJsonList(String raw, TypeReference<List<T>> typeRef, List<T> fallback) {
        if (!hasText(raw)) return fallback;
        try {
            return objectMapper.readValue(raw, typeRef);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private boolean hasText(String v) {
        return v != null && !v.isBlank();
    }
}
