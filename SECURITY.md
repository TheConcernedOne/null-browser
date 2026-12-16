# Security policy

zen-android (unofficial) is an alpha-quality community project. It has not had a professional security review.

## Reporting a vulnerability

Please **do not open a public issue** for a security problem. Use GitHub's private reporting instead: go to the **Security** tab of this repository and choose **Report a vulnerability**. Include what you found, how to reproduce it, and the app version (Settings > About).

I'll try to answer within a couple of weeks. This is a one-person project, so I can't promise a fix date.

## Supported versions

Only the latest release gets fixes.

## Things worth knowing

- **Engine updates are manual.** The web engine (GeckoView) is pinned to a specific version and only changes when a new app release is published. Security fixes in Firefox/Gecko therefore reach this app only with a new release, and later than they reach Firefox. Treat it accordingly.
- **The private-tabs passcode hides tabs; it does not encrypt anything.** It stops someone casually opening your private tabs on an unlocked phone. It is not protection against someone who has your device and the means to inspect it.
- **Releases are signed with a debug key**, not a store key (see the README).
- **Remote debugging** (Settings > About > For developers) is off by default. Leave it off unless you are using it.
- Problems in the Gecko engine itself should be reported to Mozilla through their [bug bounty / security process](https://www.mozilla.org/security/).
