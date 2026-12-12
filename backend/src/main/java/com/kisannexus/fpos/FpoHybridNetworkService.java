package com.kisannexus.fpos;

import com.kisannexus.aggregation.Aggregation;
import com.kisannexus.aggregation.AggregationRepository;
import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import jakarta.validation.constraints.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class FpoHybridNetworkService {

    private final FpoRepository fpoRepository;
    private final FpoMemberRepository memberRepository;
    private final AggregationRepository aggregationRepository;
    private final FpoCollaborationRepository collabRepository;
    private final FpoSharedOpportunityRepository opportunityRepository;
    private final DomainIdentityResolver identityResolver;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public FpoHybridNetworkService(
            FpoRepository fpoRepository,
            FpoMemberRepository memberRepository,
            AggregationRepository aggregationRepository,
            FpoCollaborationRepository collabRepository,
            FpoSharedOpportunityRepository opportunityRepository,
            DomainIdentityResolver identityResolver,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository
    ) {
        this.fpoRepository = fpoRepository;
        this.memberRepository = memberRepository;
        this.aggregationRepository = aggregationRepository;
        this.collabRepository = collabRepository;
        this.opportunityRepository = opportunityRepository;
        this.identityResolver = identityResolver;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public record FpoAggregationSummaryDto(
            Long id,
            String cropName,
            BigDecimal totalQuantity,
            String unit,
            String status,
            Instant createdAt
    ) {
    }

    public record FpoMemberDto(
            Long membershipId,
            String memberName,
            String role,
            String status,
            Instant joinedAt
    ) {
    }

    public record SharedOpportunityDto(
            Long id,
            Long ownerFpoId,
            String ownerFpoName,
            String opportunityType,
            String cropName,
            BigDecimal quantity,
            String unit,
            BigDecimal targetPrice,
            String visibility,
            String notes,
            Instant createdAt
    ) {
    }

    public record CollaborationDto(
            Long id,
            String collaborationReference,
            Long requesterFpoId,
            String requesterFpoName,
            Long partnerFpoId,
            String partnerFpoName,
            String status,
            boolean shareSupplyVisibility,
            boolean shareProcurementDemand,
            String requestNote,
            String responseNote,
            Instant createdAt
    ) {
    }

    public record NetworkFpoCardDto(
            Long id,
            String fpoName,
            String location,
            String operatingArea,
            String verificationStatus
    ) {
    }

    public record FpoDashboardDto(
            Long fpoId,
            String fpoName,
            String location,
            String operatingArea,
            String verificationStatus,
            String callerRole,
            int activeMemberCount,
            int activeAggregationCount,
            int activeCollaborationsCount,
            List<FpoAggregationSummaryDto> aggregations,
            List<FpoMemberDto> members,
            List<CollaborationDto> collaborations,
            List<SharedOpportunityDto> networkOpportunities
    ) {
    }

    public record CreateCollaborationRequest(
            @NotNull Long partnerFpoId,
            boolean shareSupplyVisibility,
            boolean shareProcurementDemand,
            @Size(max = 500) String requestNote
    ) {
    }

    public record RespondCollaborationRequest(
            boolean accept,
            @Size(max = 500) String responseNote
    ) {
    }

    public record CreateSharedOpportunityRequest(
            @NotBlank @Size(max = 32) String opportunityType,
            @NotBlank @Size(max = 120) String cropName,
            @NotNull @DecimalMin("0.001") BigDecimal quantity,
            @NotBlank @Size(max = 24) String unit,
            BigDecimal targetPrice,
            @NotBlank @Size(max = 24) String visibility,
            @Size(max = 500) String notes
    ) {
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FPO')")
    public FpoDashboardDto getMyFpoDashboard(AuthenticatedPrincipal principal) {
        Optional<FpoMember> membershipOpt = memberRepository.findByRoleAccountId(principal.roleAccountId()).stream()
                .filter(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .findFirst();
        if (membershipOpt.isEmpty()) {
            return new FpoDashboardDto(null, null, null, null, null, null,
                    0, 0, 0, List.of(), List.of(), List.of(), List.of());
        }
        FpoMember membership = membershipOpt.get();
        Fpo fpo = membership.getFpo();

        List<FpoMemberDto> members = memberRepository.findByFpoIdAndMembershipStatus(fpo.getId(), MembershipStatus.ACTIVE).stream()
                .map(m -> new FpoMemberDto(
                        m.getId(),
                        m.getRoleAccount().getUser().getFullName(),
                        m.getMembershipRole().name(),
                        m.getMembershipStatus().name(),
                        m.getJoinedAt()
                )).toList();

        List<Aggregation> aggs = aggregationRepository.findByFpoId(fpo.getId());
        List<FpoAggregationSummaryDto> aggDtos = aggs.stream()
                .map(a -> new FpoAggregationSummaryDto(
                        a.getId(),
                        a.getProduct() != null ? a.getProduct().getName() : "Produce",
                        a.getCommittedQuantity() != null ? a.getCommittedQuantity() : a.getTargetQuantity(),
                        a.getUnit() != null ? a.getUnit().name() : "KG",
                        a.getAggregationStatus() != null ? a.getAggregationStatus().name() : "OPEN",
                        a.getCreatedAt()
                )).toList();

        List<CollaborationDto> collabs = collabRepository.findForFpo(fpo.getId()).stream()
                .map(this::toCollabDto).toList();

        List<SharedOpportunityDto> visibleOpps = getVisibleNetworkOpportunities(fpo.getId());

        int activeCollabCount = (int) collabs.stream().filter(c -> "ACTIVE".equals(c.status())).count();
        return new FpoDashboardDto(
                fpo.getId(), fpo.getFpoName(), fpo.getLocation(), fpo.getOperatingArea(),
                fpo.getVerificationStatus().name(), membership.getMembershipRole().name(),
                members.size(), aggDtos.size(), activeCollabCount,
                aggDtos, members, collabs, visibleOpps
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FPO')")
    public List<NetworkFpoCardDto> discoverNetworkFpos(AuthenticatedPrincipal principal) {
        Long myFpoId = resolveActiveFpoId(principal);
        return fpoRepository.findAll().stream()
                .filter(f -> myFpoId == null || !Objects.equals(f.getId(), myFpoId))
                .map(f -> new NetworkFpoCardDto(
                        f.getId(), f.getFpoName(), f.getLocation(), f.getOperatingArea(),
                        f.getVerificationStatus().name()
                )).toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('fpo:profile:update')")
    public CollaborationDto requestCollaboration(AuthenticatedPrincipal principal, CreateCollaborationRequest req) {
        Long myFpoId = resolveActiveFpoIdOrThrow(principal);
        FpoMember adminMember = identityResolver.requireActiveFpoMembership(principal, myFpoId, true);
        if (Objects.equals(myFpoId, req.partnerFpoId())) {
            throw new IllegalArgumentException("An FPO cannot collaborate with itself");
        }
        Fpo partner = fpoRepository.findById(req.partnerFpoId())
                .orElseThrow(() -> new IllegalArgumentException("Partner FPO not found"));

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        FpoCollaboration c = new FpoCollaboration();
        c.setCollaborationReference("FPO-COL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        c.setRequesterFpo(adminMember.getFpo());
        c.setPartnerFpo(partner);
        c.setStatus("PENDING");
        c.setShareSupplyVisibility(req.shareSupplyVisibility());
        c.setShareProcurementDemand(req.shareProcurementDemand());
        c.setRequestNote(trimToNull(req.requestNote()));
        c.setInitiatedByUser(actor);
        c = collabRepository.save(c);

        recordAudit(actor, "FPO_COLLABORATION_REQUESTED", "FPO_COLLABORATION", c.getId());
        return toCollabDto(c);
    }

    @Transactional
    @PreAuthorize("hasAuthority('fpo:profile:update')")
    public CollaborationDto respondToCollaboration(AuthenticatedPrincipal principal, Long collabId, RespondCollaborationRequest req) {
        Long myFpoId = resolveActiveFpoIdOrThrow(principal);
        identityResolver.requireActiveFpoMembership(principal, myFpoId, true);

        FpoCollaboration c = collabRepository.findById(collabId)
                .orElseThrow(() -> new IllegalArgumentException("Collaboration request not found"));
        if (!Objects.equals(c.getPartnerFpo().getId(), myFpoId)) {
            throw new AccessDeniedException("Only the invited partner FPO admin can accept or reject this request");
        }
        if (!"PENDING".equals(c.getStatus())) {
            throw new IllegalStateException("Collaboration request is no longer pending");
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        c.setStatus(req.accept() ? "ACTIVE" : "REJECTED");
        c.setResponseNote(trimToNull(req.responseNote()));
        c.setRespondedByUser(actor);
        c.setRespondedAt(Instant.now());
        c = collabRepository.save(c);

        recordAudit(actor, "FPO_COLLABORATION_" + c.getStatus(), "FPO_COLLABORATION", c.getId());
        return toCollabDto(c);
    }

    @Transactional
    @PreAuthorize("hasAuthority('fpo:profile:update')")
    public CollaborationDto revokeCollaboration(AuthenticatedPrincipal principal, Long collabId) {
        Long myFpoId = resolveActiveFpoIdOrThrow(principal);
        identityResolver.requireActiveFpoMembership(principal, myFpoId, true);

        FpoCollaboration c = collabRepository.findById(collabId)
                .orElseThrow(() -> new IllegalArgumentException("Collaboration not found"));
        if (!Objects.equals(c.getRequesterFpo().getId(), myFpoId)
                && !Objects.equals(c.getPartnerFpo().getId(), myFpoId)) {
            throw new AccessDeniedException("Your FPO is not part of this collaboration");
        }
        c.setStatus("REVOKED");
        c.setRevokedAt(Instant.now());
        c = collabRepository.save(c);

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        recordAudit(actor, "FPO_COLLABORATION_REVOKED", "FPO_COLLABORATION", c.getId());
        return toCollabDto(c);
    }

    @Transactional
    @PreAuthorize("hasAuthority('fpo:profile:update')")
    public SharedOpportunityDto publishOpportunity(AuthenticatedPrincipal principal, CreateSharedOpportunityRequest req) {
        Long myFpoId = resolveActiveFpoIdOrThrow(principal);
        FpoMember adminMember = identityResolver.requireActiveFpoMembership(principal, myFpoId, true);

        FpoSharedOpportunity opp = new FpoSharedOpportunity();
        opp.setOwnerFpo(adminMember.getFpo());
        opp.setOpportunityType(req.opportunityType().trim().toUpperCase());
        opp.setCropName(req.cropName().trim());
        opp.setQuantity(req.quantity());
        opp.setUnit(req.unit().trim().toUpperCase());
        opp.setTargetPrice(req.targetPrice());
        opp.setVisibility(req.visibility().trim().toUpperCase());
        opp.setNotes(trimToNull(req.notes()));
        opp.setActive(true);
        opp = opportunityRepository.save(opp);
        return toOppDto(opp);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FPO')")
    public List<SharedOpportunityDto> listVisibleOpportunitiesForCaller(AuthenticatedPrincipal principal) {
        Long myFpoId = resolveActiveFpoId(principal);
        if (myFpoId == null) {
            return List.of();
        }
        return getVisibleNetworkOpportunities(myFpoId);
    }

    private List<SharedOpportunityDto> getVisibleNetworkOpportunities(Long viewerFpoId) {
        List<SharedOpportunityDto> out = new ArrayList<>();
        // Own FPO opportunities (including PRIVATE)
        opportunityRepository.findByOwnerFpoIdAndActiveTrueOrderByCreatedAtDesc(viewerFpoId)
                .forEach(o -> out.add(toOppDto(o)));
        // Active collaborator opportunities marked COLLABORATORS_ONLY
        for (FpoCollaboration c : collabRepository.findForFpo(viewerFpoId)) {
            if (!"ACTIVE".equals(c.getStatus())) continue;
            Long partnerId = Objects.equals(c.getRequesterFpo().getId(), viewerFpoId)
                    ? c.getPartnerFpo().getId()
                    : c.getRequesterFpo().getId();
            opportunityRepository.findByOwnerFpoIdAndActiveTrueOrderByCreatedAtDesc(partnerId).stream()
                    .filter(o -> "COLLABORATORS_ONLY".equals(o.getVisibility()))
                    .forEach(o -> out.add(toOppDto(o)));
        }
        out.sort((a, b) -> b.createdAt().compareTo(a.createdAt()));
        return out;
    }

    private Long resolveActiveFpoId(AuthenticatedPrincipal principal) {
        return memberRepository.findByRoleAccountId(principal.roleAccountId()).stream()
                .filter(m -> m.getMembershipStatus() == MembershipStatus.ACTIVE)
                .map(m -> m.getFpo().getId())
                .findFirst()
                .orElse(null);
    }

    private Long resolveActiveFpoIdOrThrow(AuthenticatedPrincipal principal) {
        Long id = resolveActiveFpoId(principal);
        if (id == null) {
            throw new AccessDeniedException("No active FPO organization membership found");
        }
        return id;
    }

    private CollaborationDto toCollabDto(FpoCollaboration c) {
        return new CollaborationDto(
                c.getId(), c.getCollaborationReference(),
                c.getRequesterFpo().getId(), c.getRequesterFpo().getFpoName(),
                c.getPartnerFpo().getId(), c.getPartnerFpo().getFpoName(),
                c.getStatus(), c.isShareSupplyVisibility(), c.isShareProcurementDemand(),
                c.getRequestNote(), c.getResponseNote(), c.getCreatedAt()
        );
    }

    private SharedOpportunityDto toOppDto(FpoSharedOpportunity o) {
        return new SharedOpportunityDto(
                o.getId(), o.getOwnerFpo().getId(), o.getOwnerFpo().getFpoName(),
                o.getOpportunityType(), o.getCropName(), o.getQuantity(), o.getUnit(),
                o.getTargetPrice(), o.getVisibility(), o.getNotes(), o.getCreatedAt()
        );
    }

    private void recordAudit(User actor, String action, String entityType, Long entityId) {
        AuditLog log = new AuditLog();
        log.setActorUser(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        auditLogRepository.save(log);
    }

    private static String trimToNull(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }
}
