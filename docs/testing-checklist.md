# Testing Checklist

Record the date, environment, evidence and actual result before marking a test passed.

| ID | Test | Expected result | Status / evidence |
|---|---|---|---|
| T01 | Start server | Binds and reports ready | Verified locally 2026-12-01 |
| T02 | Connect one client | Connection accepted | Verified locally 2026-12-01 |
| T03 | Connect three clients | All remain connected | Verified locally in ThreeClientChatTest 2026-12-01 |
| T04 | Send chat | Intended recipients receive it | Verified with two clients 2026-12-01 |
| T05 | Duplicate username | Rejected predictably | Verified locally 2026-12-01 |
| T06 | Disconnect one client | Others remain connected | Partially verified locally; three-client test pending |
| T07 | Stop server | Clients detect loss cleanly | Server stop verified; connected-client loss test pending |
| T08 | Empty/oversized input | Rejected safely | Verified in MessageProtocolTest 2026-12-01 |
| T09 | Delimiter input | Rejected safely | Verified in MessageProtocolTest 2026-12-01 |
| T10 | Split TCP frame | Reassembled correctly | Verified in ClientConnectionTest |
| T11 | Multiple frames in one read | All frames processed | Verified in ClientConnectionTest |
| T12 | Partial write | No truncation | Implementation present; stress test pending |
| T13 | LAN connection | Remote client connects | Not run on a second computer |
| T14 | Clean shutdown | Selector, channels and executor close | Verified locally 2026-12-01 |
