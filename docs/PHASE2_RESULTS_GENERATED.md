# Bằng chứng kiểm thử Giai đoạn 2

Tổng hợp 2026-12-28T11:39:51.194489+00:00 từ JUnit XML thật. Không tạo test SKIP giả.

| Phạm vi | Tổng | PASS | FAIL/ERROR | SKIP |
|---|---:|---:|---:|---:|
| Backend | 59 | 59 | 0 | 0 |
| Regression Giai đoạn 1 | 65 | 65 | 0 | 0 |

## Nhóm backend

| Nhóm | Loại | Tổng | PASS | FAIL/ERROR | SKIP |
|---|---|---:|---:|---:|---:|
| vn.edu.smartcard.backend.ApiContractTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 5 | 5 | 0 | 0 |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 11 | 11 | 0 | 0 |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 11 | 11 | 0 | 0 |
| vn.edu.smartcard.backend.ConcurrencyTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 5 | 5 | 0 | 0 |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 9 | 9 | 0 | 0 |
| vn.edu.smartcard.backend.MySqlContextTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 1 | 1 | 0 | 0 |
| vn.edu.smartcard.backend.ProtocolUnitTest | Unit / JCA, binary contract, fee rounding | 4 | 4 | 0 | 0 |
| vn.edu.smartcard.backend.SmartCardEndToEndTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 3 | 3 | 0 | 0 |
| vn.edu.smartcard.backend.TransactionSecurityTest | Spring Boot / MySQL8 integration; jCardSim khi ca yêu cầu | 10 | 10 | 0 | 0 |

## Từng ca backend

| Nhóm | Ca kiểm thử | Kết quả |
|---|---|---|
| vn.edu.smartcard.backend.ApiContractTest | dashboardAndAuditAreAvailableToAdminAndPaginated | PASS |
| vn.edu.smartcard.backend.ApiContractTest | unknownJsonAndInvalidStudentDataProduceStableErrors | PASS |
| vn.edu.smartcard.backend.ApiContractTest | openApiExposesAuthenticatedDtosAndPublicLoginWithoutEntitySecrets | PASS |
| vn.edu.smartcard.backend.ApiContractTest | forgedActorCannotEscalateAUserSessionInServiceCalls | PASS |
| vn.edu.smartcard.backend.ApiContractTest | invalidPaginationAndUnknownResourcesUseClientErrors | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | adminLoginRejectsWrongPasswordAndEnforcesRateLimit | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | expiredChallengeIsRejectedEvenWithRealSignature | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | otherStudentDataIsNotReachableThroughOwnProfileOrObjectIds | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | injectedRoleAndStudentIdFieldsAreRejected | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | wrongCardSignatureDoesNotConsumeThenCorrectSignatureWorksOnce | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | adminAndUserRoutesRejectTheOtherRoleAndAnonymous | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | revocationIsTerminalAndUnlockCannotActivateBeforePossessionProof | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | remoteCardLockOrRevokeRevokesExistingSessions(String)[1] | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | remoteCardLockOrRevokeRevokesExistingSessions(String)[2] | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | opaqueTokensAreHashedAndLogoutRevokesImmediately | PASS |
| vn.edu.smartcard.backend.AuthenticationSecurityTest | expiredSessionAndExpiredCardAreRejected | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | futurePlannedBorrowDateCannotBypassMaximumDurationAtActualHandover | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | maximumBorrowLimitAndOverdueAreRechecked | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | reservationExpirationReleasesEquipmentWithoutBorrowRecord | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | lossCompensationUsesReplacementValueAndDoesNotAlsoCreateDamageCharge | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | rejectsUnavailableEquipmentAndInvalidBorrowPeriod | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | approvalDoesNotCreateRecordAndHandoverBeforeApprovalFails | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | lostCardUsesExplicitAuditedExceptionalReturnWithoutSignature | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | cancellingReservationReleasesEquipmentAndRejectReasonIsRecorded | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | historicalFeesDoNotChangeWhenPoliciesChange | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | openIssuanceExpiresAndDoesNotBecomeActiveAutomatically | PASS |
| vn.edu.smartcard.backend.BorrowReturnRulesTest | returnRequestTimeDoesNotEndOverdueTrackingAndViolationsDoNotPreventReturn | PASS |
| vn.edu.smartcard.backend.ConcurrencyTest | concurrentLoginProofCreatesOneSession | PASS |
| vn.edu.smartcard.backend.ConcurrencyTest | twoAdminsCannotReserveSamePhysicalEquipmentForTwoStudents | PASS |
| vn.edu.smartcard.backend.ConcurrencyTest | failedBusinessTransactionDoesNotConsumeChallenge | PASS |
| vn.edu.smartcard.backend.ConcurrencyTest | concurrentSameSignedRequestHasOneCommittedEffect | PASS |
| vn.edu.smartcard.backend.ConcurrencyTest | concurrentAdminLoginsDoNotDeadlockRateLimitBucket | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | originalPhotoLargerThanCardLimitIsStoredAndIssuanceUsesSnapshot | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | databaseForeignKeysAndGeneratedUniqueCardConstraintAreActive | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | onlyOneLiveCardPerStudentAndFailedIssuanceAllowsNewUniqueCard | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | dailyLimitIsEnforcedWithoutOverflow | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | profileUpdateMarksCardOutOfSyncAndBlockingStudentRevokesSession | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | sequenceAllocationSurvivesOuterRollbackWithoutReusingLabel | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | concurrentDailySequenceIsUniqueAndChangesAtVietnamMidnight | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | registeredPublicKeyIsImmutableAndCannotBeSharedAcrossCards | PASS |
| vn.edu.smartcard.backend.IssuanceAndDatabaseTest | invalidKeyAndUnauthorizedCompletionAreRejected | PASS |
| vn.edu.smartcard.backend.MySqlContextTest | flywayCreatesSchemaAndHibernateValidatesOnActualMySql8 | PASS |
| vn.edu.smartcard.backend.ProtocolUnitTest | transactionUuidUsesNetworkByteOrderAndActionByte | PASS |
| vn.edu.smartcard.backend.ProtocolUnitTest | overdueRoundingHandlesExactDaysAndSubmillisecondFractions | PASS |
| vn.edu.smartcard.backend.ProtocolUnitTest | weakOrNonRsaKeyCannotBeRegistered | PASS |
| vn.edu.smartcard.backend.ProtocolUnitTest | loginEncodingExactlyMatchesPhaseOneBinaryContract | PASS |
| vn.edu.smartcard.backend.SmartCardEndToEndTest | actualAppletCompletesLoginBorrowHandoverReturnAndHistory | PASS |
| vn.edu.smartcard.backend.SmartCardEndToEndTest | overdueAndDamageAreChargedOnceAtPhysicalReceiptAndCanBeSettled | PASS |
| vn.edu.smartcard.backend.SmartCardEndToEndTest | firstProofActivatesPendingCardOnlyAfterAppletPinChange | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | actualSignatureOnChangedTransactionPayloadIsRejected | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | sameProofRetryReturnsSameRequestWithoutSecondBusinessEffect | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | replacementCardKeepsStudentAndBorrowHistory | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | signedBorrowCannotChangeEquipmentOrDueDateAtSubmission | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | challengeIsBoundToStudentSessionAndPurpose | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | expiredTransactionAndRevokedSessionCannotCommit | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | handoverRequiresVerifiedProofAndCardRevocationCancelsPreparedProof | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | freshPinIsRequiredByActualAppletAfterLoginAndEachSignature | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | wrongCardKeyCannotProvePossessionOfAnotherCard | PASS |
| vn.edu.smartcard.backend.TransactionSecurityTest | loginChallengeCannotAuthorizeBorrow | PASS |

## Artifact

- JAR: `backend/target/equipment-backend-0.2.0-SNAPSHOT.jar` (63592353 byte).
- SHA256: `49A034A547F3B4F2C16BA864216E75339C08C8F31EFC512148E063928F6AD63D`.
- Đã kiểm tra production JAR không có jCardSim hoặc source Applet/Host ở BOOT-INF/classes.
- Nguồn kiểm thử: `backend/target/surefire-reports/TEST-*.xml` và `target/surefire-reports/TEST-*.xml`.

## Kiểm tra JAR chạy HTTP thật

```json
{
  "openApiHttp": 200,
  "productionJarHasNoSimulator": true,
  "flywayVersions": [
    "1",
    "2"
  ],
  "operations": 61,
  "mysqlServer": "8.0.13",
  "distinctModuleSchemas": true,
  "swaggerHttp": 200,
  "anonymousProtectedHttp": 401,
  "developmentAdminConfigured": false,
  "mysqlPort": 8081,
  "verifiedAtUtc": "2026-12-28T11:38:23.2309613Z"
}
```

## 61 API operations từ OpenAPI

| Method | Path | Quyền |
|---|---|---|
| GET | `/api/v1/admin/audit-logs` | ADMIN |
| POST | `/api/v1/admin/auth/login` | Public |
| GET | `/api/v1/admin/borrow-records` | ADMIN |
| POST | `/api/v1/admin/borrow-records/{id}/exceptional-return` | ADMIN |
| GET | `/api/v1/admin/borrow-requests` | ADMIN |
| GET | `/api/v1/admin/borrow-requests/{id}` | ADMIN |
| POST | `/api/v1/admin/borrow-requests/{id}/approve` | ADMIN |
| POST | `/api/v1/admin/borrow-requests/{id}/handover` | ADMIN |
| POST | `/api/v1/admin/borrow-requests/{id}/reject` | ADMIN |
| GET | `/api/v1/admin/cards` | ADMIN |
| POST | `/api/v1/admin/cards/issuances` | ADMIN |
| GET | `/api/v1/admin/cards/issuances/{id}` | ADMIN |
| POST | `/api/v1/admin/cards/issuances/{id}/complete` | ADMIN |
| POST | `/api/v1/admin/cards/issuances/{id}/fail` | ADMIN |
| GET | `/api/v1/admin/cards/issuances/{id}/photo` | ADMIN |
| POST | `/api/v1/admin/cards/{id}/lock` | ADMIN |
| POST | `/api/v1/admin/cards/{id}/profile-sync` | ADMIN |
| POST | `/api/v1/admin/cards/{id}/revoke` | ADMIN |
| POST | `/api/v1/admin/cards/{id}/unlock` | ADMIN |
| GET | `/api/v1/admin/dashboard` | ADMIN |
| GET | `/api/v1/admin/equipment` | ADMIN |
| POST | `/api/v1/admin/equipment` | ADMIN |
| GET | `/api/v1/admin/equipment-categories` | ADMIN |
| POST | `/api/v1/admin/equipment-categories` | ADMIN |
| GET | `/api/v1/admin/equipment/{id}` | ADMIN |
| PUT | `/api/v1/admin/equipment/{id}` | ADMIN |
| POST | `/api/v1/admin/equipment/{id}/status` | ADMIN |
| GET | `/api/v1/admin/return-requests` | ADMIN |
| POST | `/api/v1/admin/return-requests/{id}/confirm` | ADMIN |
| GET | `/api/v1/admin/settings` | ADMIN |
| PUT | `/api/v1/admin/settings/{key}` | ADMIN |
| GET | `/api/v1/admin/students` | ADMIN |
| POST | `/api/v1/admin/students` | ADMIN |
| GET | `/api/v1/admin/students/{id}` | ADMIN |
| PUT | `/api/v1/admin/students/{id}` | ADMIN |
| GET | `/api/v1/admin/students/{id}/photo` | ADMIN |
| POST | `/api/v1/admin/students/{id}/photo` | ADMIN |
| POST | `/api/v1/admin/students/{id}/status` | ADMIN |
| GET | `/api/v1/admin/violations` | ADMIN |
| POST | `/api/v1/admin/violations/{id}/settle` | ADMIN |
| POST | `/api/v1/auth/logout` | Authenticated |
| GET | `/api/v1/auth/me` | Authenticated |
| POST | `/api/v1/card/auth/challenge` | Public |
| POST | `/api/v1/card/auth/verify` | Public |
| GET | `/api/v1/user/borrow-eligibility` | USER |
| GET | `/api/v1/user/borrow-records` | USER |
| GET | `/api/v1/user/borrow-requests` | USER |
| POST | `/api/v1/user/borrow-requests` | USER |
| GET | `/api/v1/user/borrow-requests/{id}` | USER |
| POST | `/api/v1/user/borrow-requests/{id}/cancel` | USER |
| GET | `/api/v1/user/equipment` | USER |
| GET | `/api/v1/user/equipment-categories` | USER |
| GET | `/api/v1/user/equipment/{id}` | USER |
| GET | `/api/v1/user/history` | USER |
| GET | `/api/v1/user/profile` | USER |
| GET | `/api/v1/user/profile/photo` | USER |
| GET | `/api/v1/user/return-requests` | USER |
| POST | `/api/v1/user/return-requests` | USER |
| POST | `/api/v1/user/transactions/challenge` | USER |
| POST | `/api/v1/user/transactions/{id}/authorize` | USER |
| GET | `/api/v1/user/violations` | USER |
