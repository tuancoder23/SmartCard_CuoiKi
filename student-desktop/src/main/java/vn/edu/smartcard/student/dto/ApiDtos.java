package vn.edu.smartcard.student.dto;
import vn.edu.smartcard.student.model.CardProfile;
import java.time.*;
import java.math.BigDecimal;
import java.util.List;

/** Read DTOs follow OpenAPI/source. No PIN field is sent in HTTP. */
public final class ApiDtos {
 private ApiDtos(){}
 public record Page<T>(List<T> items,int page,int size,long total){}
 public record Login(String token,String role,String principalId,String cardId,Instant expiresAt){@Override public String toString(){return "Login[redacted]";}}
 public record Actor(String sessionId,String principalType,String principalId,String cardId,String studentId){}
 public record Challenge(String challengeId,String purpose,String nonce,String apduData,String signedPayload,Instant expiresAt,String transactionId,String equipmentId){}
 public record Proof(String challengeId,String signature){@Override public String toString(){return "Proof[redacted]";}}
 public record Intent(String purpose,String equipmentId,String borrowRequestId,String borrowRecordId,String reason,Instant expectedBorrowAt,Instant expectedReturnAt){}
 public record Eligibility(boolean eligible,List<String> reasons,long currentlyBorrowed,long reserved,int maximum){}
 public record Profile(String id,String studentCode,String fullName,LocalDate dateOfBirth,String gender,String className,String faculty,String email,String phoneNumber,String status,long profileVersion,String photoContentType){@Override public String toString(){return "Profile[redacted]";}public boolean matches(CardProfile chip){return studentCode.equals(chip.studentCode())&&fullName.equals(chip.fullName())&&dateOfBirth.toString().equals(chip.dateOfBirth())&&gender.equals(chip.gender())&&className.equals(chip.className())&&faculty.equals(chip.faculty())&&email.equals(chip.email())&&phoneNumber.equals(chip.phoneNumber());}}
 public record Card(String id,String cardId,String studentId,String status,String publicKeyFingerprint,String appletAid,long syncedProfileVersion,boolean profileSyncRequired,Instant expiredAt){}
 public record Equipment(String id,String equipmentCode,String categoryId,String name,String description,String serialNumber,BigDecimal replacementValue,String physicalCondition,String status){}
 public record Category(String id,String name,String description,String status){}
 public record Request(String id,String studentId,String cardId,String equipmentId,String reason,Instant expectedBorrowAt,Instant expectedReturnAt,String status,Instant reservationExpiresAt,String rejectionReason){}
 public record Borrow(String id,String requestId,String studentId,String equipmentId,Instant borrowedAt,Instant dueAt,Instant returnedAt,String conditionBefore,String conditionAfter,String status){}
 public record Return(String id,String borrowId,String status,Instant requestedAt,Instant inspectedAt,String inspectedCondition,boolean exceptional,String exceptionReason){}
 public record Violation(String id,String borrowId,String type,String description,long overdueDays,BigDecimal compensationFee,BigDecimal appliedRate,String paymentStatus,Instant paidAt){}
 public record ProofStatus(String id,String purpose,String targetId,Instant expiresAt){}
 public record Dashboard(long borrowed,long pendingRequests,long approvedRequests,long overdue,long unpaidViolations,BigDecimal unpaidCompensation,Eligibility eligibility,Instant serverTime){}
 public record Workspace(Profile profile,Card card,Dashboard dashboard){}
 public record EquipmentRow(Equipment equipment,String categoryName){}
 public record RequestRow(Request request,Equipment equipment,String categoryName,Instant requestedAt,ProofStatus handoverProof){}
 public record BorrowRow(Borrow borrow,Equipment equipment,String categoryName,Return returned,ProofStatus returnProof,List<Violation> violations){}
 public record ReturnRow(Return returned,Borrow borrow,Equipment equipment,String categoryName,ProofStatus confirmationProof){}
 public record ViolationRow(Violation violation,Equipment equipment,String categoryName,Instant createdAt){}
}
