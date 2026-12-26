# Security

## Report a vulnerability

Use [GitHub private vulnerability reporting](https://github.com/lakshaykamat/daylens/security/advisories/new) if it is available. If it is unavailable, open an issue asking for a private contact channel without including exploit details, tokens or personal usage data.

Include affected versions, impact and reproduction steps in the private report. Allow time for investigation before public disclosure.

## Deployment considerations

Cloud sync is disabled by default. The optional API uses a shared bearer token. A token included in an APK can be extracted and grants access across devices. This setup is intended for trusted personal deployments. A public deployment needs user authentication and scoped authorization.

Keep signing keys, API tokens and MongoDB credentials out of source control. Use HTTPS for the API and a least-privilege database account. See [Cloud sync and API setup](docs/cloud-sync.md).
