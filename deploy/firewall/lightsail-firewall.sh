#!/usr/bin/env bash
# Lightsail 인스턴스 방화벽을 아래 상태로 맞춘다 — #159
#
#   22  (SSH)   : IPv4 전체 허용 (배포·접속용, 키 인증만 켜져 있음). IPv6는 닫음
#   80  (HTTP)  : Cloudflare IPv4 대역만 허용. IPv6는 닫음
#   443 (HTTPS) : Cloudflare IPv4 대역만 허용. IPv6는 닫음
#   그 외 포트   : 모두 닫힘 (8080 포함)
#
# put-instance-public-ports는 규칙을 하나씩 고치는 게 아니라 "전체를 이 목록으로 교체"한다.
# 목록에 없는 규칙은 지워지므로, 포트를 추가하려면 이 스크립트를 고친다.
#
# Cloudflare IP 목록은 실행할 때마다 공식 주소에서 받는다 (https://www.cloudflare.com/ips/).
# 목록이 바뀌면 이 스크립트를 다시 실행하면 된다.
#
# 사용법 (AWS CloudShell 또는 lightsail 권한이 있는 aws CLI 환경):
#   ./lightsail-firewall.sh aircheck_dev
#   ./lightsail-firewall.sh aircheck_prod
#
# CloudShell에서 받아 쓰기:
#   curl -fsSLO https://raw.githubusercontent.com/devchoi-lab/aircheck-server/main/deploy/firewall/lightsail-firewall.sh
#   bash lightsail-firewall.sh aircheck_dev
set -euo pipefail

NAME="${1:-}"
REGION="${AWS_REGION:-ap-northeast-2}"
CF_IPV4_URL="${CF_IPV4_URL:-https://www.cloudflare.com/ips-v4}"

if [[ -z "$NAME" ]]; then
  echo "사용법: $0 <인스턴스 이름>   (예: aircheck_dev, aircheck_prod)" >&2
  exit 1
fi

show_rules() {
  aws lightsail get-instance-port-states --region "$REGION" --instance-name "$NAME" \
    --query 'portStates[].[fromPort,toPort,protocol,join(`,`,cidrs),join(`,`,ipv6Cidrs)]' \
    --output text
}

# 1. Cloudflare IPv4 대역 받기 — 받다가 실패하거나 내용이 이상하면 적용하지 않는다.
#    (빈 목록으로 적용하면 80/443이 전부 막힌다)
cf_ipv4="$(curl -fsS --max-time 10 "$CF_IPV4_URL")"
cf_count="$(printf '%s\n' "$cf_ipv4" | grep -c . || true)"
if [[ "$cf_count" -lt 5 ]] || printf '%s\n' "$cf_ipv4" | grep -vqE '^[0-9]{1,3}(\.[0-9]{1,3}){3}/[0-9]{1,2}$'; then
  echo "Cloudflare IP 목록이 비었거나 형식이 이상해서 중단한다 ($CF_IPV4_URL):" >&2
  printf '%s\n' "$cf_ipv4" >&2
  exit 1
fi

# 2. 적용할 규칙(JSON) 만들기
port_infos="$(CF_IPV4="$cf_ipv4" python3 - <<'PY'
import json, os
cf = [line.strip() for line in os.environ["CF_IPV4"].splitlines() if line.strip()]
rules = [
    {"fromPort": 22,  "toPort": 22,  "protocol": "tcp", "cidrs": ["0.0.0.0/0"], "ipv6Cidrs": []},
    {"fromPort": 80,  "toPort": 80,  "protocol": "tcp", "cidrs": cf, "ipv6Cidrs": []},
    {"fromPort": 443, "toPort": 443, "protocol": "tcp", "cidrs": cf, "ipv6Cidrs": []},
]
print(json.dumps(rules))
PY
)"

# 3. 현재 규칙과 바뀔 규칙을 보여 주고 확인받기
echo "== 인스턴스: $NAME ($REGION)"
echo
echo "== 현재 규칙 (fromPort toPort protocol IPv4 IPv6)"
show_rules
echo
echo "== 적용할 규칙"
echo "22   22   tcp  0.0.0.0/0                (IPv6 닫음)"
echo "80   80   tcp  Cloudflare IPv4 ${cf_count}개  (IPv6 닫음)"
echo "443  443  tcp  Cloudflare IPv4 ${cf_count}개  (IPv6 닫음)"
echo "그 외 포트는 모두 닫힘"
echo

read -r -p "이대로 적용할까요? [y/N] " answer
if [[ "$answer" != "y" && "$answer" != "Y" ]]; then
  echo "취소했다. 아무것도 바꾸지 않았다."
  exit 0
fi

# 4. 적용
aws lightsail put-instance-public-ports --region "$REGION" --instance-name "$NAME" \
  --port-infos "$port_infos" --query 'operation.status' --output text

echo
echo "== 적용 후 규칙"
show_rules
