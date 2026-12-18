# Google Cloud Vision OCR

`infra/ocr`는 상품 캡처의 원본 이미지에서 글자, 단어별 좌표와 신뢰도를 추출한다.
`domain/media`에서 `OcrClient`를 주입받아 사용한다. 상품명과 가격 후보를 고르는 로직,
이미지 업로드, `POST /api/v1/media/ocr` 컨트롤러는 별도 구현 대상이다.

## Google Cloud 준비

1. [Google Cloud Console](https://console.cloud.google.com/)에서 프로젝트를 생성하거나 선택한다.
2. 해당 프로젝트에 결제 계정을 연결한다.
3. [Cloud Vision API](https://console.cloud.google.com/apis/library/vision.googleapis.com)를 활성화한다.
4. [Google Cloud CLI](https://cloud.google.com/sdk/docs/install)를 설치하고 로컬 개발 계정으로 인증한다.

```bash
gcloud auth application-default login
gcloud auth application-default set-quota-project YOUR_PROJECT_ID
```

`YOUR_PROJECT_ID`에는 프로젝트 표시 이름이나 숫자 대신 프로젝트 ID를 입력한다.
개발 계정에 해당 프로젝트의 `serviceusage.services.use` 권한이 필요하다.
권한이 없다면 프로젝트 관리자가 `roles/serviceusage.serviceUsageConsumer` 역할을 부여한다.

로컬 개발에는 API 키나 서비스 계정 JSON 키를 발급할 필요가 없다.
각 팀원이 자신의 계정으로 인증하며, SDK가 로컬 ADC 인증정보를 자동으로 찾는다.
IntelliJ에서도 같은 OS 사용자로 실행하면 해당 인증정보를 사용한다.

## 애플리케이션 설정

로컬 `.env`의 기존 DB 설정을 유지하고 다음 값을 추가한다. 운영 환경에서는 실제 프로세스 환경변수로 전달한다.

```properties
OCR_ENABLED=true
OCR_GOOGLE_PROJECT_ID=YOUR_PROJECT_ID
OCR_TIMEOUT=8s
OCR_MAX_IMAGE_BYTES=10485760
```

| 설정 | 기본값 | 의미 |
|---|---|---|
| `OCR_ENABLED` | `false` | 활성화 여부. 비활성화 시 Google SDK 클라이언트와 인증정보를 생성하지 않는다. |
| `OCR_GOOGLE_PROJECT_ID` | 빈 값 | 호출의 할당량·과금 프로젝트. 활성화 시 필수다. |
| `OCR_TIMEOUT` | `8s` | Google OCR RPC 제한 시간. 1ms 이상, 10초 미만이다. |
| `OCR_MAX_IMAGE_BYTES` | `10485760` | 전송할 이미지의 최대 바이트 수. 최대 10MiB다. |

설정 후 앱을 다시 실행한다. 비활성화된 OCR을 호출하면 기존 공통 예외 처리로
`503 FEATURE_UNAVAILABLE`을 반환하며, 임의의 인식 결과를 반환하지 않는다.

## 호출 및 후속 구현 기준

- 공식 Java SDK의 gRPC 전송으로 원본 이미지 바이트를 전달한다. GCS 버킷은 필요하지 않다.
- `TEXT_DETECTION` 한 기능만 요청한다. 언어는 자동 감지하며 단어별 신뢰도 반환을 활성화한다.
- 자동 재시도는 하지 않는다. 타임아웃 후 반복 과금과 긴 대기를 피한다.
- `OcrResult`는 전체 텍스트와 단어별 텍스트·신뢰도·좌표를 제공한다. 글자가 없으면 빈 결과가 정상 응답이다.
- PNG·JPEG·WebP 헤더와 용량을 검사한다. 파일 전체의 디코딩 유효성은 OCR 공급자가 검사한다.
- 기능명세의 HEIC 입력은 업로드 단계에서 원본 전체를 JPEG/PNG로 변환한 뒤 전달해야 한다.
  변환 기능은 이번 초기 연동에 포함되지 않는다. 썸네일의 1:1 자르기 결과로 OCR을 수행하지 않는다.
- RPC 제한 시간은 인증 토큰 갱신, 이미지 변환, 업로드, 상품 정보 후처리를 포함한
  HTTP 요청 전체 제한 시간이 아니다. API 구현 시 전체 10초 처리 기준과 수동 입력 전환을 함께 연결한다.
- 외부 오류는 `OCR_TIMEOUT`(504), `OCR_UNAVAILABLE`(503), `OCR_FAILED`(502)로 변환한다.
  공급자의 상세 오류 메시지를 클라이언트에 반환하지 않는다.

## 배포 인증

Google Cloud 배포 환경에서는 런타임에 연결한 서비스 계정, AWS 등 외부 환경에서는
Workload Identity Federation을 통해 ADC를 제공한다. 배포 환경이 결정된 뒤 연결한다.

`GOOGLE_APPLICATION_CREDENTIALS`로 인증 설정 파일을 지정할 경우 **OS 프로세스 환경변수**로
설정해야 한다. Spring의 `.env` import만으로는 SDK의 환경변수가 설정되지 않는다.
인증 파일은 저장소 밖에 보관한다. 저장소의 `.secrets/`도 Git에서 제외하지만 키 공유 용도로 사용하지 않는다.

## 검증

자동 테스트는 Google에 요청하지 않고 SDK 응답을 대체한다. 설정 바인딩, 비활성화 동작,
타임아웃·재시도 설정, 요청 구성, 응답 변환, 입력 검증과 오류 처리를 검사한다.
실제 인식률과 프로젝트 권한은 Google Cloud 설정 후 상품 캡처로 별도 검증해야 한다.

공식 문서:

- [Vision 인증과 ADC](https://cloud.google.com/vision/docs/authentication)
- [지원 이미지 형식과 크기](https://cloud.google.com/vision/docs/supported-files)
- [Cloud Vision 요금](https://cloud.google.com/vision/pricing)
