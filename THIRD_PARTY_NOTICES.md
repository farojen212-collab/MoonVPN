# Third-party notices

Moon VPN bundles the components below. Each stays under its own license; the license texts that
have to travel with the binaries are in [`licenses/`](licenses). Moon VPN itself is GPL-3.0
([LICENSE](LICENSE)).

## Tor — BSD-3-Clause

`app/src/main/jniLibs/arm64-v8a/libtor.so` and `app/src/main/jniLibs/armeabi-v7a/libtor.so` are the
unmodified `libtor.so` from an official [Orbot](https://github.com/guardianproject/orbot-android)
release: Tor 0.4.9.18, statically linked with OpenSSL 3.5.10.

- Copyright (c) 2001-2004, Roger Dingledine; Copyright (c) 2004-2006, Roger Dingledine, Nick Mathewson; Copyright (c) 2007-2026, The Tor Project, Inc.
- Orbot: Copyright (c) 2009-2026, Nathan Freitas, The Guardian Project (3-clause BSD)
- License texts: [`licenses/Tor-LICENSE.txt`](licenses/Tor-LICENSE.txt), [`licenses/Orbot-LICENSE.txt`](licenses/Orbot-LICENSE.txt)
- This product includes software developed by the OpenSSL Project for use in the OpenSSL Toolkit (http://www.openssl.org/)

## Geph — MPL-2.0

`app/src/main/assets/geph/libgeph-arm.so` is the unmodified 32-bit ARM engine from the official
[Geph 5](https://github.com/geph-official/geph5) build. The Source Code Form of that binary is
governed by the Mozilla Public License 2.0, a copy of which is in
[`licenses/Geph-MPL-2.0.txt`](licenses/Geph-MPL-2.0.txt); the source is available from the Geph
repository above.

## MLM VPN — GPL-3.0

The broker and broker-key values in `core/GephConfig.kt` and the JSON-RPC control-protocol handling
in `core/GephControl.kt` are adapted from [MLM VPN](https://github.com/mlmvpn) (GPL-3.0). Moon VPN
is distributed under the same license.

## Psiphon — GPL-3.0

`app/libs/psiphon-repacked.aar` is the official `ca.psiphon.aar` with its package names rewritten by
`tools/repack_psiphon.py` so two Go runtimes can live in one APK; it ships with the official
embedded server list and config in `app/src/main/assets/`. See [psiphon.ca](https://psiphon.ca) and
[psiphon-tunnel-core](https://github.com/Psiphon-Labs/psiphon-tunnel-core).

## Xray

`app/libs/libv2ray.aar` is [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite), which
packages [Xray-core](https://github.com/XTLS/Xray-core). See those repositories for their license
terms.

## Free WireGuard server lists

The free WireGuard profiles the app fetches come from public lists on GitHub
(morpheusadam/v2ray-config, Argh73/VpnConfigCollector, Argh94/Proxy-List, Argh94/V2RayAutoConfig,
10ium/VpnClashFaCollector). They are third-party data, not part of Moon VPN, and carry no warranty.
