package com.sdp.catchapp.domain.policy.repository;

import com.sdp.catchapp.domain.policy.entity.PolicyDocument;
import com.sdp.catchapp.domain.policy.enums.PolicyType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface PolicyRepository extends Repository<PolicyDocument, Long> {

	// 목록에서는 전문을 읽지 않고 각 종류별 최신 시행본의 메타데이터만 조회한다.
	@Query("""
			select p.policyType as policyType, p.title as title, p.version as version, p.effectiveDate as effectiveDate
			from PolicyDocument p
			where p.effectiveDate = (
				select max(d.effectiveDate) from PolicyDocument d
				where d.policyType = p.policyType and d.effectiveDate <= :today
			)
			""")
	List<Metadata> findCurrentDocuments(LocalDate today);

	Optional<PolicyDocument> findFirstByPolicyTypeAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
			PolicyType policyType, LocalDate today);

	interface Metadata {
		PolicyType getPolicyType();

		String getTitle();

		String getVersion();

		LocalDate getEffectiveDate();
	}
}
