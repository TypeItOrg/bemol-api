-- Institutions sign in on their own subdomain: http://cboero.localhost:3000 in development.
UPDATE institutions
SET public_subdomain = 'cboero'
WHERE institution_id = '019e18e4-d919-76d8-9848-7f1b14e64452'
  AND public_subdomain IS NULL;
