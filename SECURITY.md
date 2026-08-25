# Security Policy

## Supported versions

ServiceFlow is a portfolio project under active development. Security fixes are
applied to the latest revision of the `main` branch.

## Reporting a vulnerability

Please do not open a public issue for a suspected vulnerability. Use GitHub's
private vulnerability-reporting flow from the repository Security tab, or
contact the repository owner privately through GitHub if that flow is not
available.

Include the affected endpoint or component, reproduction steps, likely impact,
and any suggested mitigation. Do not include real credentials, tokens, customer
data, or destructive proof-of-concept payloads.

## Security boundaries

- Production secrets are supplied through environment variables.
- Local demo credentials are intentionally non-production and profile-gated.
- Production first-admin provisioning is disabled by default, never overwrites an identity, and
  should be disabled with its credential variables removed after the first deployment smoke test.
- JWTs are short-lived bearer credentials; treat captured tokens as passwords.
- Dependency, secret, and container scans supplement review but do not replace it.
