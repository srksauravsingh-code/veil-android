# VEIL owner operations

Owner management currently uses the authenticated Supabase project dashboard and SQL editor, not a separate public admin login.

Project: veil-chat (Mumbai). Access should be limited to authorized project administrators with multi-factor authentication enabled. Verify the owner's account using the provider's own authentication and account settings; never grant a founder role based solely on an unverified email or user-supplied metadata.

## Read-only checks

```sql
select veil_private.admin_overview();
select * from veil_private.admin_report_queue();
```

The moderation queue contains reported public community text. Do not export or disclose it unnecessarily. Private encrypted conversations are not decrypted by this console.

## Moderation
Review reports and document decisions with the existing owner-only functions. Confirm a violation or dismiss a mistaken report using the specific report ID. Audit records are retained. Review any abuse incident promptly, avoid retaining unnecessary personal information, and use the provider's access controls to remove departing staff.

## Emergency shutdown
To disable public communities:
```sql
select veil_private.admin_set_communities(false);
```

Keep communities disabled until a verified support contact, responsible moderator, and safety and incident-response process are operational.

## Owner onboarding status
A separate application-level founder account has not been verified or granted. The operator must complete identity verification through an authorized account before any dedicated administrative authentication is enabled.
