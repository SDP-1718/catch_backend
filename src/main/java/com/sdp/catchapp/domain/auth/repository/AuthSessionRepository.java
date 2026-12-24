package com.sdp.catchapp.domain.auth.repository;

import com.sdp.catchapp.domain.auth.entity.AuthSession;
import java.time.Duration;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AuthSessionRepository {

	private final JdbcClient jdbc;
	private final long ttlSeconds;

	public AuthSessionRepository(JdbcClient jdbc, @Value("${catch.auth.session-ttl}") Duration ttl) {
		this.jdbc = jdbc;
		this.ttlSeconds = ttl.toSeconds();
		if (ttlSeconds < 1) {
			throw new IllegalArgumentException("catch.auth.session-ttl must be at least one second");
		}
	}

	public AuthSession create(String tokenHash, long kakaoId, @Nullable String nickname, @Nullable String imageUrl) {
		return jdbc.sql("""
				insert into auth_session
					(token_hash, kakao_id, member_id, suggested_nickname, profile_image_url, expires_at)
				select :hash, login.kakao_id, m.id,
					case when m.id is null then :nickname end,
					case when m.id is null then :imageUrl end,
					statement_timestamp() + :ttl * interval '1 second'
				from (values (:kakaoId)) as login(kakao_id)
				left join member m on m.kakao_id = login.kakao_id
				returning id, member_id, suggested_nickname, profile_image_url
				""")
				.param("hash", tokenHash)
				.param("kakaoId", kakaoId)
				.param("nickname", nickname)
				.param("imageUrl", imageUrl)
				.param("ttl", ttlSeconds)
				.query(AuthSession.class)
				.single();
	}

	// 만료 검사와 연장을 한 문장으로 처리해 동시 요청이 삭제된 세션을 되살리지 않도록 한다.
	public Optional<AuthSession> renew(String tokenHash) {
		return jdbc.sql("""
				update auth_session
				set expires_at = greatest(expires_at, statement_timestamp() + :ttl * interval '1 second')
				where token_hash = :hash and expires_at > statement_timestamp()
				returning id, member_id, suggested_nickname, profile_image_url
				""")
				.param("hash", tokenHash)
				.param("ttl", ttlSeconds)
				.query(AuthSession.class)
				.optional();
	}

	public boolean delete(long id) {
		return jdbc.sql("delete from auth_session where id = :id").param("id", id).update() == 1;
	}

	public void deleteExpired() {
		jdbc.sql("delete from auth_session where expires_at <= statement_timestamp()").update();
	}
}
