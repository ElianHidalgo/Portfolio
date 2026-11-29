-- Publications are append-only; the profile is a single row that is only updated.
revoke update, delete on publishing.publication from portfolio_app;
revoke insert, delete on profile.profile from portfolio_app;
