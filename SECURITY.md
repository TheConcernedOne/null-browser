# Security policy

zen-android (unofficial) is a one-person community project. It has not had a professional security review.

## Reporting a vulnerability

<!-- Owner: turn on Settings > Code security > Private vulnerability reporting. Until it is on, the button below does not exist. -->
Please **do not open a public issue** for a security problem. Use GitHub's private reporting instead: go to the **Security** tab of this repository and choose **Report a vulnerability**. Include what you found, how to reproduce it, and the app version (Settings > About shows it, for example `1.0.0`).

If there is no **Report a vulnerability** button, open a public issue titled "Security contact request" with no details of the problem, and I will reply with a private way to send it.

I'll try to answer within a couple of weeks. This is a one-person project, so I can't promise a fix date.

## Supported versions

Only the latest release gets fixes.

## Things worth knowing

- **Engine updates are manual.** The web engine (GeckoView) is pinned to a specific version and only changes when a new app release is published. Security fixes in Firefox/Gecko therefore reach this app only with a new release, and later than they reach Firefox. Treat it accordingly.
- **The private-tabs passcode hides tabs; it does not encrypt anything.** It stops someone casually opening your private tabs on an unlocked phone. It is not protection against someone who has your device and the means to inspect it.
- **Releases are signed with a debug key**, not a store key (see the README). The same APK updates in place; a build made from source on another PC has a different signature and cannot update over a release.
- **Remote debugging** (Settings > About > For developers) is off by default. Leave it off unless you are using it.
- **What the app stores and sends** is described in [PRIVACY.md](PRIVACY.md), including what is not yet verified.
- Problems in the Gecko engine itself should be reported to Mozilla through their [bug bounty / security process](https://www.mozilla.org/security/).
