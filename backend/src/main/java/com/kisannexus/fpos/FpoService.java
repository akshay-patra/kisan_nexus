package com.kisannexus.fpos;

import com.kisannexus.aggregation.Aggregation;
import com.kisannexus.aggregation.AggregationRepository;
import com.kisannexus.aggregation.AggregationService;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.FpoMembershipRole;
import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.security.AuthenticatedPrincipal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FpoService {

    private final FpoRepository fpoRepository;
    private final AggregationRepository aggregationRepository;
    private final DomainIdentityResolver domainIdentityResolver;

    public FpoService(
            FpoRepository fpoRepository,
            AggregationRepository aggregationRepository,
            DomainIdentityResolver domainIdentityResolver
    ) {
        this.fpoRepository = fpoRepository;
        this.aggregationRepository = aggregationRepository;
        this.domainIdentityResolver = domainIdentityResolver;
    }

    public record FpoUpdateRequest(
            String fpoName,
            String location,
            String operatingArea
    ) {
    }

    public record FpoProfileResponse(
            Long id,
            String fpoName,
            String registrationNumber,
            String location,
            String operatingArea,
            VerificationStatus verificationStatus,
            FpoMembershipRole callerMembershipRole,
            MembershipStatus callerMembershipStatus
    ) {
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('fpo:profile:read') and @fpoGuard.isActiveMember(#fpoId, principal)")
    public FpoProfileResponse getFpoProfile(Long fpoId, AuthenticatedPrincipal principal) {
        FpoMember membership = domainIdentityResolver.requireActiveFpoMembership(principal, fpoId, false);
        Fpo fpo = membership.getFpo();
        return toResponse(fpo, membership);
    }

    @Transactional
    @PreAuthorize("hasAuthority('fpo:profile:update') and @fpoGuard.isActiveAdmin(#fpoId, principal)")
    public FpoProfileResponse updateFpoProfile(
            Long fpoId,
            FpoUpdateRequest request,
            AuthenticatedPrincipal principal
    ) {
        FpoMember adminMembership = domainIdentityResolver.requireActiveFpoMembership(principal, fpoId, true);
        Fpo fpo = adminMembership.getFpo();
        if (request.fpoName() != null && !request.fpoName().isBlank()) {
            fpo.setFpoName(request.fpoName().trim());
        }
        if (request.location() != null) {
            fpo.setLocation(request.location().trim());
        }
        if (request.operatingArea() != null) {
            fpo.setOperatingArea(request.operatingArea().trim());
        }
        fpo = fpoRepository.save(fpo);
        return toResponse(fpo, adminMembership);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('aggregation:read:own') and @fpoGuard.isActiveMember(#fpoId, principal)")
    public List<AggregationService.AggregationResponse> listAggregations(
            Long fpoId,
            AuthenticatedPrincipal principal
    ) {
        domainIdentityResolver.requireActiveFpoMembership(principal, fpoId, false);
        return aggregationRepository.findByFpoId(fpoId).stream()
                .map(this::toAggregationResponse)
                .toList();
    }

    private FpoProfileResponse toResponse(Fpo fpo, FpoMember membership) {
        return new FpoProfileResponse(
                fpo.getId(),
                fpo.getFpoName(),
                fpo.getRegistrationNumber(),
                fpo.getLocation(),
                fpo.getOperatingArea(),
                fpo.getVerificationStatus(),
                membership.getMembershipRole(),
                membership.getMembershipStatus()
        );
    }

    private AggregationService.AggregationResponse toAggregationResponse(Aggregation agg) {
        return new AggregationService.AggregationResponse(
                agg.getId(),
                agg.getFpo().getId(),
                agg.getFpo().getFpoName(),
                agg.getProduct().getId(),
                agg.getProduct().getName(),
                agg.getTargetQuantity(),
                agg.getCommittedQuantity(),
                agg.getUnit(),
                agg.getAggregationStatus(),
                agg.getAggregationDate()
        );
    }
}
