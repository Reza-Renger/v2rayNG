"""Drives gorbeNG on an emulator: imports two servers, connects, chains them and takes screenshots.

The two servers are SOCKS5 proxies in this script. The emulator reaches this machine as 10.0.2.2.
"""
import os
import re
import socket
import struct
import subprocess
import sys
import threading
import time
import urllib.request
import xml.etree.ElementTree as ET

APP = "com.gorbeng.app"
OUT = "ui-test"
HOST = "10.0.2.2"
FIRST, SECOND = 10801, 10802
seen = {FIRST: [], SECOND: []}
failures = []


def receive(sock, count):
    data = b""
    while len(data) < count:
        part = sock.recv(count - len(data))
        if not part:
            raise OSError("closed")
        data += part
    return data


def pipe(source, target):
    try:
        while data := source.recv(65536):
            target.sendall(data)
    except OSError:
        pass
    finally:
        for sock in (source, target):
            try:
                sock.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass


def serve_client(client, port):
    try:
        _, methods = receive(client, 2)
        receive(client, methods)
        client.sendall(b"\x05\x00")
        _, command, _, kind = receive(client, 4)
        if kind == 1:
            host = socket.inet_ntoa(receive(client, 4))
        elif kind == 3:
            host = receive(client, receive(client, 1)[0]).decode()
        else:
            host = socket.inet_ntop(socket.AF_INET6, receive(client, 16))
        target_port = struct.unpack(">H", receive(client, 2))[0]
        if command != 1:
            client.sendall(b"\x05\x07\x00\x01" + bytes(6))
            client.close()
            return
        seen[port].append((host, target_port))
        remote = socket.create_connection(("127.0.0.1" if host == HOST else host, target_port), 10)
        remote.settimeout(None)
        client.sendall(b"\x05\x00\x00\x01" + bytes(6))
        threading.Thread(target=pipe, args=(remote, client), daemon=True).start()
        pipe(client, remote)
    except OSError:
        client.close()


def serve(port):
    server = socket.create_server(("0.0.0.0", port), backlog=128)
    while True:
        client, _ = server.accept()
        threading.Thread(target=serve_client, args=(client, port), daemon=True).start()


def adb(*args, binary=False, timeout=60):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    return result.stdout if binary else result.stdout.decode("utf-8", "replace")


def shell(command):
    return adb("shell", command)


def nodes():
    for _ in range(4):
        shell("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        text = shell("cat /sdcard/ui.xml")
        start = text.find("<?xml")
        if start >= 0:
            try:
                return list(ET.fromstring(text[start:].strip().encode()).iter("node"))
            except ET.ParseError:
                pass
        time.sleep(1)
    return []


def label(node):
    return node.get("text") or node.get("content-desc") or ""


def center(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
    return (left + right) // 2, (top + bottom) // 2


def find(text, partial=False):
    found = nodes()
    for node in found:
        if label(node) == text:
            return node
    if partial:
        for node in found:
            if text in label(node):
                return node
    return None


def wait(text, seconds=20, partial=False):
    end = time.time() + seconds
    while time.time() < end:
        node = find(text, partial)
        if node is not None:
            return node
        time.sleep(1)
    visible = [label(n) for n in nodes() if label(n)]
    raise AssertionError(f"'{text}' is not on the screen. Visible: {visible[:40]}")


def press(node):
    x, y = center(node)
    shell(f"input tap {x} {y}")
    time.sleep(1.5)


def tap(text, seconds=20, partial=False):
    press(wait(text, seconds, partial))


def tab(text):
    """The tabs are at the bottom; pages may show the same word further up."""
    wait(text)
    press(max((n for n in nodes() if label(n) == text), key=lambda n: center(n)[1]))


def first_switch():
    switch = next((n for n in nodes() if n.get("checkable") == "true"), None)
    if switch is None:
        raise AssertionError("there is no switch on this page")
    return switch


def scroll(down):
    first, last = (1500, 900) if down else (900, 1900)
    shell(f"input swipe 540 {first} 540 {last} 300")
    time.sleep(1)


def flip(text):
    """Presses the switch on the same row as this text."""
    for _ in range(3):
        found = nodes()
        row = next((n for n in found if label(n) == text), None)
        switches = [n for n in found if n.get("checkable") == "true"]
        if row is not None and switches:
            y = center(row)[1]
            switch = min(switches, key=lambda n: abs(center(n)[1] - y))
            if abs(center(switch)[1] - y) < 130:
                press(switch)
                scroll(down=False)
                return
        scroll(down=True)
    raise AssertionError(f"there is no switch next to '{text}'")


def screenshot(name):
    from PIL import Image
    path = f"{OUT}/{name}.png"
    with open(path, "wb") as file:
        file.write(adb("exec-out", "screencap", "-p", binary=True))
    image = Image.open(path).convert("RGB")
    image.thumbnail((540, 1200))
    image.save(f"{OUT}/{name}.jpg", quality=80)
    os.remove(path)


def step(name, action):
    print(f"== {name}", flush=True)
    try:
        action()
        print("   passed", flush=True)
        return True
    except Exception as error:  # every failure has to reach the summary
        failures.append(f"{name}: {error}")
        print(f"::error::UI test: {name}: {error}", flush=True)
        try:
            screenshot("failed-" + re.sub(r"\W+", "-", name))
        except Exception:
            pass
        return False


def open_app():
    # A slow emulator shows "Pixel Launcher isn't responding" on top of the app.
    shell("settings put global hide_error_dialogs 1; am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
    waiting = find("Wait")
    if waiting is not None:
        press(waiting)
    shell(f"monkey -p {APP} -c android.intent.category.LAUNCHER 1")
    time.sleep(4)


def share(link):
    shell(f"am start -n {APP}/com.v2ray.ang.ui.UrlSchemeActivity -a android.intent.action.SEND "
          f"-t text/plain --es android.intent.extra.TEXT '{link}'")
    time.sleep(4)


def import_servers():
    share(f"socks://Og==@{HOST}:{FIRST}#Germany-First")
    share(f"socks://Og==@{HOST}:{SECOND}#Finland-Second")
    open_app()
    wait("Germany-First", 30)


def import_raw_json_link():
    """Panels write links like this one, which is not a valid address."""
    share('vless://11111111-1111-4111-8111-111111111111@192.0.2.1:443?type=xhttp&security=tls'
          '&extra={"xPaddingBytes":"100-1000"}#Raw-Json')
    open_app()
    tab("Servers")
    wait("Raw-Json", 20)
    tab("Home")


def connect():
    tap("Connect")
    wait("Connected", 60)
    if not seen[FIRST]:
        raise AssertionError("no traffic reached the selected server")


def public_address():
    """The address websites see. The name is looked up on the phone, so this needs working DNS too."""
    for host in ("api.ipify.org", "ipv4.icanhazip.com"):
        # -4: the emulator has an IPv6 address, but the machine below it has no IPv6 internet.
        # The input stays open for a while: the emulator drops the answer once the request side is closed.
        answer = shell(f"(printf 'GET / HTTP/1.0\\r\\nHost: {host}\\r\\n\\r\\n'; sleep 6)"
                       f" | timeout 25 nc -4 -w 20 {host} 80 2>&1")
        found = re.search(r"\d+\.\d+\.\d+\.\d+\s*$", answer)
        if found:
            return found.group(0).strip()
        print(f"   {host} did not tell the address: {answer[-200:]!r}", flush=True)
    return ""


def wait_for_address(accept, message):
    address = ""
    for _ in range(5):
        address = public_address()
        if address and accept(address):
            return address
        time.sleep(3)
    raise AssertionError(f"{message} (address: '{address}')")


def psiphon_runs():
    return "libpsiphon.so" in shell("ps -A -o ARGS 2>/dev/null; ps -A")


def psiphon_stops():
    wait("Not connected", 30)
    end = time.time() + 15
    while psiphon_runs():
        if time.time() > end:
            raise AssertionError("Psiphon still runs after it was turned off")
        time.sleep(1)


def psiphon_alone():
    """Without any server in the list."""
    # Without a VPN the emulator has the address of this machine.
    with urllib.request.urlopen("https://api.ipify.org", timeout=20) as response:
        before = response.read().decode().strip()
    wait("Auto (fastest)")
    flip("Psiphon")
    wait("Connected", 110)
    wait("Connected via Psiphon")
    if not psiphon_runs():
        raise AssertionError("the Psiphon program is not running")
    wait_for_address(lambda address: address != before, "websites do not see an address of Psiphon")
    time.sleep(3)
    screenshot("home-psiphon")
    flip("Psiphon")
    psiphon_stops()
    for _ in range(5):
        if has_internet():
            return
        time.sleep(3)
    raise AssertionError("the normal connection did not come back")


def psiphon_before_server():
    """The test server has a private address, which Psiphon cannot reach. It must not be reached without Psiphon."""
    # First the other way round: Psiphon is reached through the test server, which can reach the internet.
    before = len(seen[FIRST])
    flip("Psiphon")
    wait("Connected", 110)
    wait("Connected: Germany-First \u2192 Psiphon")
    if len(seen[FIRST]) == before:
        raise AssertionError("Psiphon did not go through the selected server")
    wait_for_address(lambda _: True, "no page came through the server and Psiphon")
    screenshot("home-server-psiphon")
    flip("Route my server through Psiphon")
    wait("Connected: Psiphon \u2192 Germany-First", 110)
    before = len(seen[FIRST])
    wait("The server is not answering", 90)
    screenshot("home-psiphon-server")
    if len(seen[FIRST]) != before:
        raise AssertionError("the server was reached without Psiphon")
    flip("Route my server through Psiphon")
    wait("Connected: Germany-First \u2192 Psiphon", 110)
    flip("Psiphon")
    psiphon_stops()


def two_stage():
    flip("Two-stage connection")
    wait("Choose the second server")
    screenshot("picker")
    if find("Germany-First") is not None:
        raise AssertionError("the first server is offered as the second one")
    before = len(seen[SECOND])
    tap("Finland-Second")
    # Both test servers share one address on purpose, which has to raise the warning.
    tap("OK")
    wait("Stage 1", 20)
    first_top = center(wait("Germany-First"))[1]
    second_top = center(wait("Finland-Second"))[1]
    if first_top >= second_top:
        raise AssertionError("the two stages are in the wrong order")
    end = time.time() + 60
    while (HOST, SECOND) not in seen[FIRST]:
        if time.time() > end:
            raise AssertionError("the second server was not reached through the first one")
        time.sleep(1)
    wait("Connected", 60)
    if len(seen[SECOND]) == before:
        raise AssertionError("no traffic reached the second server")


def chain_is_strict():
    """Back to one server: the one that was used before the second stage was added."""
    flip("Two-stage connection")
    wait("Server", 20)
    if find("Finland-Second") is not None:
        raise AssertionError("turning off did not go back to the first server")


def disconnect():
    wait("Disconnect", 30)
    tap("Disconnect")
    wait("Not connected", 30)


def has_internet():
    """Asks a public address for an answer. Private ones may go around the VPN on purpose, and a mere
    connection proves nothing, because the tunnel can accept it on the phone itself."""
    # The shell is an ordinary user of the VPN, unlike gorbeNG itself.
    return "HTTP/" in shell("printf 'HEAD / HTTP/1.0\\r\\nHost: one.one.one.one\\r\\n\\r\\n'"
                            " | timeout 10 nc -w 6 1.1.1.1 80 2>/dev/null")


def kill_switch():
    """A server whose settings the core refuses must leave the phone without internet, not without VPN."""
    if not has_internet():
        raise AssertionError("the check itself does not work: no connection without a VPN")
    tab("Settings")
    wait("Kill switch")
    press(first_switch())
    screenshot("kill-switch")
    share("vless://11111111-1111-4111-8111-111111111111@192.0.2.2:443?type=tcp&encryption=broken#Broken")
    open_app()
    tab("Servers")
    tap("Broken")
    tab("Home")
    tap("Connect")
    wait("Internet is blocked", 40)
    screenshot("home-blocked")
    if has_internet():
        raise AssertionError("traffic still leaves the phone while it is said to be blocked")
    tap("Allow internet without VPN")
    wait("Not connected", 30)
    time.sleep(2)
    if not has_internet():
        raise AssertionError("the internet did not come back after it was allowed")
    tab("Servers")
    tap("Germany-First")
    tab("Home")
    tap("Connect")
    wait("Connected", 60)
    disconnect()
    tab("Settings")
    press(first_switch())
    tab("Home")


def search():
    tab("Servers")
    wait("Finland-Second")
    screenshot("servers")
    press(next(n for n in nodes() if "earch" in label(n)))
    shell("input text 'socks%sfinland'")
    end = time.time() + 15
    while find("Germany-First") is not None:
        if time.time() > end:
            raise AssertionError("the list is not filtered")
        time.sleep(1)
    wait("Finland-Second")
    shell("input keyevent BACK")
    time.sleep(1)
    shell("input keyevent BACK")
    time.sleep(1)


def pages():
    open_app()
    tab("Subscriptions")
    wait("Add and get servers")
    screenshot("subscriptions")
    tab("Settings")
    wait("Appearance")
    screenshot("settings")
    shell("input swipe 500 1700 500 500 400")
    time.sleep(1)
    screenshot("settings-more")
    tap("Tools")
    wait("Speed test")
    screenshot("tools")
    shell("input keyevent BACK")
    time.sleep(1)
    tab("Home")


def themes():
    for theme in ("Dark", "AMOLED"):
        tab("Settings")
        tap(theme)
        tab("Home")
        screenshot(f"home-{theme.lower()}")
        tab("Servers")
        screenshot(f"servers-{theme.lower()}")
    tab("Settings")
    tap("Light")


def persian():
    shell(f"cmd locale set-app-locales {APP} --locales fa")
    time.sleep(4)
    open_app()
    tab("\u062E\u0627\u0646\u0647")
    screenshot("home-persian")
    tab("\u062A\u0646\u0638\u06CC\u0645\u0627\u062A")
    screenshot("settings-persian")


def no_crash():
    crashes = adb("logcat", "-b", "crash", "-d")
    if APP in crashes:
        lines = [line for line in crashes.splitlines() if "Exception" in line or "Error" in line]
        raise AssertionError("the app crashed: " + " | ".join(lines[:3]))


def main():
    os.makedirs(OUT, exist_ok=True)
    for port in seen:
        threading.Thread(target=serve, args=(port,), daemon=True).start()
    shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    shell(f"appops set {APP} ACTIVATE_VPN allow")

    def first_start():
        open_app()
        wait("Home", 60)
        screenshot("home-empty")

    if step("first start", first_start):
        if not step("Psiphon without a server", psiphon_alone):
            open_app()
            if find("Disconnect") is not None:
                tap("Disconnect")
        if step("import", import_servers):
            if step("connect", connect):
                time.sleep(5)
                screenshot("home-connected")
                if step("two-stage connection", two_stage):
                    screenshot("home-two-stage")
                    step("turn two-stage off", chain_is_strict)
                step("disconnect", disconnect)
                step("Psiphon before the server", psiphon_before_server)
            step("link with raw JSON", import_raw_json_link)
            step("kill switch", kill_switch)
            step("search", search)
        step("pages", pages)
        step("themes", themes)
        step("persian", persian)
    step("no crash", no_crash)
    with open(f"{OUT}/logcat.txt", "w", encoding="utf-8") as file:
        file.write("\n".join(adb("logcat", "-d").splitlines()[-4000:]))
    with open(f"{OUT}/summary.md", "w", encoding="utf-8") as file:
        file.write("### UI test on the emulator\n\n")
        file.write("\n".join(f"- FAILED {item}" for item in failures) or "All steps passed.")
        file.write("\n")
    sys.exit(1 if failures else 0)


main()
