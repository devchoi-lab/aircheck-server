"""
Lightsail 인스턴스 방화벽을 아래 상태로 맞춘다 — #159

    22  (SSH)   : IPv4 전체 허용 (배포·접속용, 키 인증만 켜져 있음). IPv6는 닫음
    80  (HTTP)  : Cloudflare IPv4 대역만 허용. IPv6는 닫음
    443 (HTTPS) : Cloudflare IPv4 대역만 허용. IPv6는 닫음
    그 외 포트   : 모두 닫힘 (8080 포함)

주의: put-instance-public-ports는 규칙을 하나씩 고치는 게 아니라 "전체를 이 목록으로 교체"한다.
목록에 없는 규칙은 지워지므로, 포트를 추가하려면 아래 build_rules()를 고친다.

Cloudflare IP 목록은 실행할 때마다 공식 주소에서 받는다 (https://www.cloudflare.com/ips/).
목록이 바뀌면 이 스크립트를 다시 실행하면 된다.

실행 환경: AWS CloudShell (콘솔에 로그인한 본인 권한으로 aws CLI가 동작한다)
외부 라이브러리 없이 Python 표준 라이브러리 + aws CLI만 쓴다.

사용법:
    curl -fsSLO https://raw.githubusercontent.com/devchoi-lab/aircheck-server/main/deploy/firewall/lightsail_firewall.py
    python3 lightsail_firewall.py                 # 인스턴스 목록 보기
    python3 lightsail_firewall.py aircheck_dev
    python3 lightsail_firewall.py aircheck_prod
"""

import ipaddress
import json
import os
import subprocess
import sys
import urllib.error
import urllib.request

REGION = os.environ.get("AWS_REGION", "ap-northeast-2")
CLOUDFLARE_IPV4_URL = os.environ.get("CF_IPV4_URL", "https://www.cloudflare.com/ips-v4")

# Cloudflare 대역이 이보다 적으면 받다가 잘린 것으로 보고 중단한다 (2026-11 기준 15개)
MIN_CLOUDFLARE_RANGES = 5


def fetch_cloudflare_ipv4() -> list[str]:
    """Cloudflare IPv4 대역을 받는다. 비었거나 형식이 이상하면 중단한다.

    빈 목록으로 적용하면 80/443이 전부 막히므로, 이상하면 절대 적용하지 않는다.
    """
    # Python 기본 User-Agent(Python-urllib)로 요청하면 Cloudflare가 403을 준다 → 이름을 붙여 보낸다.
    request = urllib.request.Request(CLOUDFLARE_IPV4_URL, headers={"User-Agent": "aircheck-firewall-script"})
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            text = response.read().decode()
    except (urllib.error.URLError, TimeoutError) as error:
        stop(f"Cloudflare IP 목록을 받지 못해 중단한다 ({CLOUDFLARE_IPV4_URL}): {error}")

    ranges = [line.strip() for line in text.splitlines() if line.strip()]

    if len(ranges) < MIN_CLOUDFLARE_RANGES:
        stop(f"Cloudflare IP 목록이 {len(ranges)}개뿐이라 중단한다 ({CLOUDFLARE_IPV4_URL})")

    for cidr in ranges:
        try:
            ipaddress.IPv4Network(cidr)
        except ValueError:
            stop(f"Cloudflare IP 목록에 IPv4 대역이 아닌 값이 있어 중단한다: {cidr!r}")

    return ranges


def build_rules(cloudflare_ipv4: list[str]) -> list[dict]:
    """적용할 방화벽 규칙 전체. 여기에 없는 포트는 닫힌다."""
    return [
        {"fromPort": 22, "toPort": 22, "protocol": "tcp", "cidrs": ["0.0.0.0/0"], "ipv6Cidrs": []},
        {"fromPort": 80, "toPort": 80, "protocol": "tcp", "cidrs": cloudflare_ipv4, "ipv6Cidrs": []},
        {"fromPort": 443, "toPort": 443, "protocol": "tcp", "cidrs": cloudflare_ipv4, "ipv6Cidrs": []},
    ]


def aws(*args: str) -> str:
    """aws lightsail 명령을 실행하고 출력을 돌려준다. 실패하면 에러를 보여 주고 중단한다."""
    command = ["aws", "lightsail", *args, "--region", REGION]
    result = subprocess.run(command, capture_output=True, text=True)
    if result.returncode != 0:
        stop(f"aws 명령 실패:\n{result.stderr.strip()}")
    return result.stdout


def current_rules(instance: str) -> list[dict]:
    output = aws("get-instance-port-states", "--instance-name", instance, "--output", "json")
    return json.loads(output)["portStates"]


def print_rules(rules: list[dict]) -> None:
    for rule in sorted(rules, key=lambda r: r["fromPort"]):
        port = rule["fromPort"] if rule["fromPort"] == rule["toPort"] else f"{rule['fromPort']}-{rule['toPort']}"
        ipv4 = describe(rule.get("cidrs", []))
        ipv6 = describe(rule.get("ipv6Cidrs", []))
        print(f"  {port:<6} {rule['protocol']:<4} IPv4: {ipv4:<28} IPv6: {ipv6}")


def describe(cidrs: list[str]) -> str:
    """대역 목록을 사람이 읽기 쉽게 줄인다."""
    if not cidrs:
        return "닫힘"
    if cidrs in (["0.0.0.0/0"], ["::/0"]):
        return "전체 허용"
    if len(cidrs) > 3:
        return f"{len(cidrs)}개 대역 ({cidrs[0]} ...)"
    return ", ".join(cidrs)


def stop(message: str) -> None:
    print(message, file=sys.stderr)
    sys.exit(1)


def print_usage_with_instances() -> None:
    """인스턴스 이름 없이 실행하면 사용법과 이 리전의 인스턴스 목록을 보여 준다."""
    print("사용법: python3 lightsail_firewall.py <인스턴스 이름>\n")

    command = ["aws", "lightsail", "get-instances", "--region", REGION,
               "--query", "instances[].name", "--output", "text"]
    result = subprocess.run(command, capture_output=True, text=True)

    if result.returncode == 0 and result.stdout.split():
        print(f"== {REGION} 리전의 인스턴스")
        for name in result.stdout.split():
            print(f"  {name}")
    else:
        # 권한이 없거나 aws CLI가 없는 곳에서 실행한 경우 — 직접 확인할 명령을 알려 준다.
        print("인스턴스 목록을 가져오지 못했다. 아래 명령으로 직접 확인한다:")
        print(f"  {' '.join(command[:-4])} --query 'instances[].name' --output text")


def main() -> None:
    if len(sys.argv) != 2:
        print_usage_with_instances()
        sys.exit(1)
    instance = sys.argv[1]

    cloudflare_ipv4 = fetch_cloudflare_ipv4()
    new_rules = build_rules(cloudflare_ipv4)

    print(f"== 인스턴스: {instance} ({REGION})\n")
    print("== 현재 규칙")
    print_rules(current_rules(instance))
    print("\n== 적용할 규칙 (여기 없는 포트는 닫힘)")
    print_rules(new_rules)
    print()

    answer = input("이대로 적용할까요? [y/N] ")
    if answer.strip().lower() != "y":
        print("취소했다. 아무것도 바꾸지 않았다.")
        return

    aws("put-instance-public-ports", "--instance-name", instance, "--port-infos", json.dumps(new_rules))

    print("\n== 적용 후 규칙")
    print_rules(current_rules(instance))


if __name__ == "__main__":
    main()
