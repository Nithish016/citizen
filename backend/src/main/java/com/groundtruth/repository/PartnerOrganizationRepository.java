package com.groundtruth.repository;

import com.groundtruth.model.PartnerOrganization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PartnerOrganizationRepository extends JpaRepository<PartnerOrganization, String> {
    List<PartnerOrganization> findByCityIdOrderByCreatedAtDesc(String cityId);
    List<PartnerOrganization> findByCityIdAndApprovalStatusOrderByNameAsc(String cityId, String approvalStatus);
    List<PartnerOrganization> findByOwnerUserIdOrderByCreatedAtDesc(String ownerUserId);
}
