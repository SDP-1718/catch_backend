package com.sdp.catchapp.infra.kakao;

import org.jspecify.annotations.Nullable;

public record KakaoProfile(long id, @Nullable String nickname, @Nullable String imageUrl) {
}
