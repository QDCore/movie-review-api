# AWS EC2 배포 가이드

GitHub Actions 로 이미지를 만들어 EC2 에 자동 배포한다.

```
git push → CI(테스트) → CD(이미지 빌드 → GHCR 업로드 → EC2 에서 교체) → 헬스 체크
```

무거운 Gradle 빌드는 GitHub 러너에서 한다. EC2 는 완성된 이미지를 받아 실행만 하므로
RAM 1GB 인스턴스에서도 배포 중에 서버가 멈추지 않는다.

---

## 1. EC2 인스턴스 생성

AWS 콘솔 → EC2 → **인스턴스 시작**

| 항목 | 값 | 이유 |
|------|-----|------|
| 이름 | `movie-review-api` | |
| AMI | **Ubuntu Server LTS (64비트 x86)** — Quick Start 기본 LTS 사용 | ⚠️ **`64비트(Arm)` 을 고르면 안 된다.** 빌드한 이미지가 x86 이라 실행되지 않는다 |
| 인스턴스 유형 | **t3.micro** | 2 vCPU / 1GB RAM |
| 키 페어 | 새로 생성 → **`.pem` 파일 다운로드** | **이 파일은 다시 받을 수 없다.** 잃어버리면 접속 불가 |
| 스토리지 | **8GB gp3** | Docker 이미지가 쌓이므로 그 이하는 위험 |

### 보안 그룹 (방화벽)

| 유형 | 포트 | 소스 | 설명 |
|------|------|------|------|
| SSH | 22 | `0.0.0.0/0` | ⚠️ 아래 설명 참고 |
| HTTP | 80 | `0.0.0.0/0` | API 공개용 |

#### SSH 를 전체 개방하는 이유

CD 워크플로가 GitHub Actions 러너에서 EC2 로 SSH 접속한다.
러너는 매번 다른 IP 를 쓰고, GitHub 이 공개하는 IP 대역은 수천 개라
보안 그룹 규칙(기본 60개 제한)에 넣을 수 없다.

**"내 IP" 로만 제한하면 배포가 다음 오류로 실패한다.**

```
drone-scp error: dial tcp <EC2_IP>:22: i/o timeout
```

Ubuntu AMI 는 비밀번호 로그인이 비활성화(`PasswordAuthentication no`)되어 있어
키 파일 없이는 접속할 수 없다. 다만 봇의 로그인 시도가 로그에 쌓인다.

**더 안전하게 하려면** 배포할 때만 러너 IP 를 보안 그룹에 추가하고 끝나면 제거하는 방식이 있다.
IAM 사용자와 액세스 키가 추가로 필요하다.

> MySQL(3306), Redis(6379) 는 **절대 열지 않는다.** 컨테이너끼리만 통신하면 되고,
> 열어두면 몇 시간 안에 공격 대상이 된다.

### 탄력적 IP (선택)

인스턴스를 중지했다 켜면 공인 IP 가 바뀐다. 고정하려면 **탄력적 IP** 를 할당해 연결한다.
단, **인스턴스에 연결되지 않은 탄력적 IP 는 요금이 부과**되므로 쓰지 않을 거면 반드시 릴리스한다.

---

## 2. 요금 관리 (먼저 설정할 것)

AWS 콘솔 → **Billing and Cost Management** → **Budgets** → 예산 생성

- 유형: 비용 예산
- 금액: 월 `$5` 정도
- 알림: 실제 비용이 **80% 도달 시** 이메일

크레딧으로 결제되더라도 사용량을 눈으로 확인할 수 있다.

---

## 3. 서버 초기 설정

### 접속

```bash
chmod 400 movie-review.pem
ssh -i movie-review.pem ubuntu@<퍼블릭_IP>
```

> Windows PowerShell 에서 `chmod` 는 없다. `.pem` 파일 속성 → 보안 → 상속 사용 안 함 →
> 본인 계정만 남기면 된다. Git Bash 를 쓰면 위 명령이 그대로 동작한다.

### 스왑 메모리 2GB 생성 (필수)

RAM 1GB 에 앱 + MySQL + Redis 를 올리면 물리 메모리가 부족하다.
스왑이 없으면 컨테이너가 임의로 죽는다(OOMKilled).

```bash
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
free -h
```

`Swap` 행에 `2.0Gi` 가 보이면 된다. `/etc/fstab` 에 추가했으므로 재부팅해도 유지된다.

### Docker 설치

아래 명령은 `$VERSION_CODENAME` 으로 OS 코드명을 자동 인식하므로 Ubuntu LTS 버전과 무관하게 동작한다.
(Docker 공식 저장소가 해당 코드명을 제공하는지는 https://download.docker.com/linux/ubuntu/dists/ 에서 확인할 수 있다.)

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
```

### sudo 없이 docker 쓰기

```bash
sudo usermod -aG docker ubuntu
```

**적용하려면 SSH 를 끊고 다시 접속해야 한다.** 배포 스크립트가 `sudo` 없이 `docker` 를
호출하므로 이 설정이 빠지면 배포가 실패한다.

### 확인

```bash
docker run --rm hello-world
mkdir -p ~/movie-review
```

---

## 4. GitHub Secrets 등록

저장소 → Settings → Secrets and variables → Actions → **New repository secret**

| 이름 | 값 |
|------|-----|
| `EC2_HOST` | EC2 퍼블릭 IP (또는 도메인) |
| `EC2_USER` | `ubuntu` |
| `EC2_SSH_KEY` | **`.pem` 파일 전체 내용** (`-----BEGIN ...` 부터 `-----END ...` 까지) |
| `TMDB_ACCESS_TOKEN` | TMDB Read Access Token |
| `JWT_SECRET` | Base64 인코딩된 32바이트 이상 문자열 |
| `DB_NAME` | `moviereview` |
| `DB_USERNAME` | `movie` |
| `DB_PASSWORD` | 직접 정한 비밀번호 |
| `DB_ROOT_PASSWORD` | 직접 정한 비밀번호 (위와 다르게) |

`JWT_SECRET` 은 아래로 만든다. **로컬 개발용 기본값을 운영에 그대로 쓰지 않는다.**

```bash
openssl rand -base64 48
```

> Secrets 는 등록 후 다시 볼 수 없고, 로그에도 `***` 로 가려진다.

### 배포 스위치 켜기

Settings → Secrets and variables → Actions → **Variables** 탭 → New repository variable

| 이름 | 값 |
|------|-----|
| `DEPLOY_ENABLED` | `true` |

이 값이 `true` 일 때만 EC2 배포 단계가 실행된다.
Secrets 를 다 넣기 전에 배포가 돌아 실패하는 것을 막기 위한 장치다.

---

## 5. 배포

`main` 에 push 하면 자동으로 진행된다. 수동 실행도 가능하다.

저장소 → Actions → **CD** → Run workflow

### 확인

```bash
curl http://<퍼블릭_IP>/api/health
curl "http://<퍼블릭_IP>/api/movies?query=inception"
```

### 서버에서 상태 보기

```bash
cd ~/movie-review
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f app
free -h          # 메모리 / 스왑 사용량
```

---

## 6. 자주 겪는 문제

| 증상 | 원인 / 해결 |
|------|-------------|
| `Permission denied (publickey)` | `EC2_SSH_KEY` 에 `.pem` **전체**가 들어갔는지 확인. 앞뒤 `-----BEGIN/END-----` 줄 포함 |
| 배포 중 `docker: permission denied` | `usermod -aG docker ubuntu` 후 **재접속**을 안 했다 |
| `unauthorized` (이미지 pull 실패) | 워크플로 권한 문제. `packages: read` 가 있는지 확인 |
| 앱이 떴다 죽기를 반복 | 메모리 부족. `free -h` 로 스왑 확인 |
| MySQL 접속 실패 | 앱이 MySQL healthy 를 기다리는지 확인. 첫 기동은 40초 이상 걸린다 |
| 헬스 체크 타임아웃 | 보안 그룹에서 80 포트가 열려 있는지 확인 |

## 7. 비용 절감 / 정리

```bash
# 잠시 안 쓸 때: 인스턴스 중지 (스토리지 요금만 발생)
# 완전히 정리할 때는 콘솔에서 인스턴스 종료(terminate) + 탄력적 IP 릴리스
```

사용하지 않는 **탄력적 IP**, **EBS 스냅샷**, **오래된 GHCR 이미지**가 요금의 주범이다.
