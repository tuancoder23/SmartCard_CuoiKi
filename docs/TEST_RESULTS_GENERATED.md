# Kết quả tự động Host / jCardSim

Tạo từ JUnit XML lúc 2026-12-28 07:18:17Z. Không bao gồm JCIDE/JAVACOS hoặc thẻ vật lý.

| Nhóm | Tổng | PASS | FAIL/ERROR | SKIP |
|---|---:|---:|---:|---:|
| vn.edu.smartcard.CryptoTest | 4 | 4 | 0 | 0 |
| vn.edu.smartcard.FirstSliceTest | 3 | 3 | 0 | 0 |
| vn.edu.smartcard.HostToolTest | 1 | 1 | 0 | 0 |
| vn.edu.smartcard.IssuanceTest | 8 | 8 | 0 | 0 |
| vn.edu.smartcard.PersistenceTest | 14 | 14 | 0 | 0 |
| vn.edu.smartcard.PinManagementTest | 6 | 6 | 0 | 0 |
| vn.edu.smartcard.ProfilePhotoTest | 15 | 15 | 0 | 0 |
| vn.edu.smartcard.SecurityTest | 14 | 14 | 0 | 0 |
| **Tổng** | **65** | **65** | **0** | **0** |

## Chi tiết từng ca

| Nhóm | Tên kiểm thử | Kết quả |
|---|---|---|
| vn.edu.smartcard.CryptoTest | pbkdf2HmacSha256KnownAnswers | PASS |
| vn.edu.smartcard.CryptoTest | rfc3394Section46KnownAnswerAndIntegrityCheck | PASS |
| vn.edu.smartcard.CryptoTest | rfc5869TestCaseOneExtractAndFirstExpandBlock | PASS |
| vn.edu.smartcard.CryptoTest | rfc7914Section11Pbkdf2HmacSha256First32Octets | PASS |
| vn.edu.smartcard.FirstSliceTest | issuanceRequiresCompleteProfileAndPhoto | PASS |
| vn.edu.smartcard.FirstSliceTest | newCardReportsUnissuedAndRejectsUserAuthentication | PASS |
| vn.edu.smartcard.FirstSliceTest | cardCannotBeIssuedWithoutIssuerProof | PASS |
| vn.edu.smartcard.HostToolTest | manualHostToolFlowWorksThroughTheSameTransportContract | PASS |
| vn.edu.smartcard.IssuanceTest | protocolRejectsUnknownClaInsAndInvalidParameters | PASS |
| vn.edu.smartcard.IssuanceTest | invalidCardIdIsRejected(String)[1] | PASS |
| vn.edu.smartcard.IssuanceTest | invalidCardIdIsRejected(String)[2] | PASS |
| vn.edu.smartcard.IssuanceTest | invalidCardIdIsRejected(String)[3] | PASS |
| vn.edu.smartcard.IssuanceTest | invalidCardIdIsRejected(String)[4] | PASS |
| vn.edu.smartcard.IssuanceTest | unauthenticatedReadsFail | PASS |
| vn.edu.smartcard.IssuanceTest | cardIdCannotBeChangedOrCardReissuedWhenActive | PASS |
| vn.edu.smartcard.IssuanceTest | unissuedCardDoesNotExposeIdentityOrData | PASS |
| vn.edu.smartcard.PersistenceTest | modifiedProfileIsRejectedBeforePlaintext | PASS |
| vn.edu.smartcard.PersistenceTest | persistentRecordBytesAreEncrypted | PASS |
| vn.edu.smartcard.PersistenceTest | modifiedPhotoIvCiphertextOrMacIsRejectedBeforePlaintext(int)[1] | PASS |
| vn.edu.smartcard.PersistenceTest | modifiedPhotoIvCiphertextOrMacIsRejectedBeforePlaintext(int)[2] | PASS |
| vn.edu.smartcard.PersistenceTest | modifiedPhotoIvCiphertextOrMacIsRejectedBeforePlaintext(int)[3] | PASS |
| vn.edu.smartcard.PersistenceTest | corruptionInLaterPhotoChunkPreventsReturningEvenFirstChunk | PASS |
| vn.edu.smartcard.PersistenceTest | cardsHaveDifferentMasterSecrets | PASS |
| vn.edu.smartcard.PersistenceTest | resetBeforeSlotCommitKeepsOldPinAndWrappedKeyPair | PASS |
| vn.edu.smartcard.PersistenceTest | pinChangeOnlyChangesWrappingAndKeepsMasterIdentityAndCiphertext | PASS |
| vn.edu.smartcard.PersistenceTest | badWrappedMasterKeyPreventsCompletePinAuthentication | PASS |
| vn.edu.smartcard.PersistenceTest | swappingPhotoChunksIsDetected | PASS |
| vn.edu.smartcard.PersistenceTest | logoutDeselectAndResetWipeKeysAndVerifiedPin(int)[1] | PASS |
| vn.edu.smartcard.PersistenceTest | logoutDeselectAndResetWipeKeysAndVerifiedPin(int)[2] | PASS |
| vn.edu.smartcard.PersistenceTest | logoutDeselectAndResetWipeKeysAndVerifiedPin(int)[3] | PASS |
| vn.edu.smartcard.PinManagementTest | threeWrongPinsBlockAcrossReset | PASS |
| vn.edu.smartcard.PinManagementTest | temporaryPinCannotSignLoginOrTransaction | PASS |
| vn.edu.smartcard.PinManagementTest | changePinNeedsVerifiedOldPin | PASS |
| vn.edu.smartcard.PinManagementTest | correctPinRestoresRetriesBeforeBlock | PASS |
| vn.edu.smartcard.PinManagementTest | malformedAndUnchangedPinsAreRejected | PASS |
| vn.edu.smartcard.PinManagementTest | temporaryPinOnlyAllowsChangeAndNewPinRequiresReauthentication | PASS |
| vn.edu.smartcard.ProfilePhotoTest | oversizedOrEmptyPhotoIsRejected(int)[1] | PASS |
| vn.edu.smartcard.ProfilePhotoTest | oversizedOrEmptyPhotoIsRejected(int)[2] | PASS |
| vn.edu.smartcard.ProfilePhotoTest | oversizedOrEmptyPhotoIsRejected(int)[3] | PASS |
| vn.edu.smartcard.ProfilePhotoTest | maximumConfiguredPhotoRoundTrips | PASS |
| vn.edu.smartcard.ProfilePhotoTest | interruptedPhotoUpdateKeepsLastCommittedVersion | PASS |
| vn.edu.smartcard.ProfilePhotoTest | duplicateOrOutOfOrderChunkIsRejected | PASS |
| vn.edu.smartcard.ProfilePhotoTest | partialUploadCannotCommit | PASS |
| vn.edu.smartcard.ProfilePhotoTest | updateProfileNeedsBothIssuerProofAndUnlockedDataKeys | PASS |
| vn.edu.smartcard.ProfilePhotoTest | hostCompressedJpegRoundTripsWithSameSha256 | PASS |
| vn.edu.smartcard.ProfilePhotoTest | unicodeProfileAndPhotoRoundTrip | PASS |
| vn.edu.smartcard.ProfilePhotoTest | chunkLengthMustMatchDeclaredTotal | PASS |
| vn.edu.smartcard.ProfilePhotoTest | invalidPhotoReadOffsetIsRejected(int)[1] | PASS |
| vn.edu.smartcard.ProfilePhotoTest | invalidPhotoReadOffsetIsRejected(int)[2] | PASS |
| vn.edu.smartcard.ProfilePhotoTest | invalidPhotoReadOffsetIsRejected(int)[3] | PASS |
| vn.edu.smartcard.ProfilePhotoTest | invalidUtf8OrTlvCannotReplaceExistingProfile | PASS |
| vn.edu.smartcard.SecurityTest | issuerProofCannotBeReplayed | PASS |
| vn.edu.smartcard.SecurityTest | logoutAndErrorsClearAuthentication(int)[1] | PASS |
| vn.edu.smartcard.SecurityTest | logoutAndErrorsClearAuthentication(int)[2] | PASS |
| vn.edu.smartcard.SecurityTest | lockAndUnlockNeedIssuerProofAndDoNotResetPinTries | PASS |
| vn.edu.smartcard.SecurityTest | wrongIssuerCannotAuthenticateAndNonceIsSingleUse | PASS |
| vn.edu.smartcard.SecurityTest | deselectClearsSession | PASS |
| vn.edu.smartcard.SecurityTest | blockedPinCannotBeRestoredByAdministrativeUnlock | PASS |
| vn.edu.smartcard.SecurityTest | grantIsConsumedByTheVeryNextCommand | PASS |
| vn.edu.smartcard.SecurityTest | cardsHaveDistinctIdentityKeys | PASS |
| vn.edu.smartcard.SecurityTest | eachTransactionNeedsFreshPinAndSignatureBindsEveryField | PASS |
| vn.edu.smartcard.SecurityTest | cardSignsChallengeAndHostRejectsChangedChallenge | PASS |
| vn.edu.smartcard.SecurityTest | loginAuthenticationDoesNotGrantTheNextTransaction | PASS |
| vn.edu.smartcard.SecurityTest | issuerProofCannotAuthorizeDifferentPayload | PASS |
| vn.edu.smartcard.SecurityTest | resetClearsSessionButPreservesEncryptedData | PASS |

Nguồn: `target/surefire-reports/TEST-*.xml`. Test-only reflection mô phỏng lỗi bộ nhớ; không có debug APDU trong CAP.
