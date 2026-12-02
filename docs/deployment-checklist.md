# Deployment checklist

## Credential rotation — operator action

A Neon role password was visible in a shared screenshot. Its rotation cannot be
verified from repository files. In Neon, reset that role's password yourself,
then update `DB_PASSWORD` for account, catalog, and order in Render and in your
local IntelliJ configurations. Redeploy all affected services. Never paste the
new password into chat or commit it. The computer-use tool requires manual
handoff for changing authentication credentials.

## Publish this release

1. Review and push the verified changes to GitHub.
2. In Render catalog Environment, add `ACCOUNT_URL` using Account's public
   HTTPS origin (`https://ecom-account.onrender.com`), without `/api`.
3. Deploy Account, then catalog/order, then rebuild the static frontend.
4. Verify all backend `/health` endpoints, then register a test account on the
   live frontend. Test add, quantity change, remove, checkout, order history,
   refresh, logout and sign-in. No real payment details are needed.
5. Verify the frontend shows the cold-start notice and no diagnostic user IDs,
   API addresses, or raw HTTP error messages.
6. Check a normal account cannot access `/api/admin/orders`, change products,
   or read/delete another account's order. Automated equivalents run locally.

## Scope of verification

The automated browser test and screenshots use isolated local Docker data.
Passing them does not by itself prove the current Render deployment contains
this release or that the Neon password has been rotated.
