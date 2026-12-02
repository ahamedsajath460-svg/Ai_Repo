# Testing report

Status: source written and statically checked only (JS syntax, XML well-formedness). It has not been compiled or run on a device. Run this checklist on a device after the first build.

| Area | Check | Result |
|---|---|---|
| Calculator | 12+7=19, 9-12=-3, 3×4÷6=2, 50%=0.5, 200+10%=200.1, 1/0=Error, 0.1+0.2=0.3, delete/clear | pending |
| PIN | create, mismatch rejected, enter PIN + = opens vault, wrong PIN acts as calculator | pending |
| Throttle | 5 wrong 4–8 digit entries, then correct PIN is refused until lockout ends | pending |
| PIN change | wrong current rejected, new PIN works, old PIN fails | pending |
| Biometric | toggle only when enrolled; hold = opens vault; cancel keeps lock | pending |
| Apps | list shows launchable apps with icons (Android 8, 11, 14); search; refresh | pending |
| Selection | toggle persists after force-stop and reboot | pending |
| Launch | private app opens; returning shows calculator (auto-lock) | pending |
| Launcher | set as Home; private apps absent from grid; calculator present | pending |
| WebView | no network requests; external URL navigation blocked; screenshot blocked | pending |
