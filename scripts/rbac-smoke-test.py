#!/usr/bin/env python3
import json
import os
import sys
import urllib.error
import urllib.request


BASE_URL = os.getenv("RBAC_BASE_URL", "http://127.0.0.1:8080/api").rstrip("/")
PASSWORD = os.getenv("RBAC_PASSWORD", "admin123")
TIMEOUT = int(os.getenv("RBAC_TIMEOUT_SEC", "8"))

ACCOUNTS = ["ops_read", "order_op", "finance_op", "perm_op"]


def http_json(method, path, token=None, payload=None):
    url = f"{BASE_URL}{path}"
    body = None if payload is None else json.dumps(payload).encode("utf-8")
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT) as resp:
            text = resp.read().decode("utf-8", "ignore")
            return resp.getcode(), parse_json(text), text
    except urllib.error.HTTPError as err:
        text = err.read().decode("utf-8", "ignore")
        return err.code, parse_json(text), text
    except Exception as err:
        return 0, {"message": str(err)}, str(err)


def parse_json(text):
    try:
        return json.loads(text)
    except Exception:
        return {}


def login(username):
    status, data, raw = http_json(
        "POST",
        "/admin/auth/login",
        payload={"username": username, "password": PASSWORD},
    )
    token = ((data.get("data") or {}).get("token")) if isinstance(data, dict) else None
    return status, data, raw, token


def is_forbidden(http_status, body):
    code = body.get("code") if isinstance(body, dict) else None
    return http_status == 403 or code == 403


def is_success(http_status, body):
    code = body.get("code") if isinstance(body, dict) else None
    return http_status == 200 and (code in (0, 200, None))


def main():
    print(f"RBAC base url: {BASE_URL}")
    print(f"RBAC timeout: {TIMEOUT}s")
    print("")

    tokens = {}
    login_fail = False
    for username in ACCOUNTS:
        status, body, _raw, token = login(username)
        if token:
            tokens[username] = token
            print(f"[LOGIN PASS] {username} http={status}")
        else:
            login_fail = True
            msg = body.get("message") if isinstance(body, dict) else ""
            print(f"[LOGIN FAIL] {username} http={status} msg={msg}")

    if login_fail:
        print("\n登录失败，终止后续检查。请确认：")
        print("- 后端地址 RBAC_BASE_URL 是否正确")
        print("- 测试账号是否已由 sql/schema.sql 全量初始化（内含 RBAC 种子）")
        print("- 4 个账号密码是否与 RBAC_PASSWORD 一致")
        return 2

    cases = [
        # ops_read: read allowed, writes forbidden
        ("ops_read", "GET", "/admin/order/page?current=1&size=5", None, "allow"),
        ("ops_read", "POST", "/admin/order/1/to-pool", {}, "deny"),
        ("ops_read", "GET", "/admin/permission/roles", None, "deny"),
        # order_op: order write allowed, finance denied
        ("order_op", "GET", "/admin/order/page?current=1&size=5", None, "allow"),
        ("order_op", "POST", "/admin/order/1/to-pool", {}, "allow_or_biz"),
        ("order_op", "GET", "/admin/finance/summary", None, "deny"),
        # finance_op: finance allowed, order denied
        ("finance_op", "GET", "/admin/finance/refunds?current=1&size=5", None, "allow"),
        ("finance_op", "POST", "/admin/finance/withdrawal/audit/1", {"approve": True, "remark": "smoke"}, "allow_or_biz"),
        ("finance_op", "GET", "/admin/order/page?current=1&size=5", None, "deny"),
        # perm_op: permission allowed, order denied
        ("perm_op", "GET", "/admin/permission/roles", None, "allow"),
        ("perm_op", "GET", "/admin/order/page?current=1&size=5", None, "deny"),
    ]

    print("\n== RBAC Smoke Matrix ==")
    passed = 0
    failed = 0

    for username, method, path, payload, expect in cases:
        status, body, raw = http_json(method, path, token=tokens[username], payload=payload)
        msg = body.get("message") if isinstance(body, dict) else ""
        ok = False

        if expect == "allow":
            ok = is_success(status, body)
        elif expect == "deny":
            ok = is_forbidden(status, body)
        elif expect == "allow_or_biz":
            # 写操作可能因业务状态（如 id 不存在/状态不满足）失败，但不应是权限拒绝
            ok = not is_forbidden(status, body)

        if ok:
            passed += 1
            print(f"[PASS] {username:10s} {method:4s} {path} -> http={status}, msg={msg}")
        else:
            failed += 1
            short = raw[:120].replace("\n", " ")
            print(f"[FAIL] {username:10s} {method:4s} {path} -> http={status}, msg={msg}, raw={short}")

    print(f"\nResult: pass={passed}, fail={failed}, total={len(cases)}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
