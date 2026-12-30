// DTOs mirror source controllers/services. Contract checked against live OpenAPI in E2E.
export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}
export interface Session {
  token: string;
  role: string;
  principalId: string;
  cardId: string | null;
  expiresAt: string;
}
export interface Actor {
  sessionId: string;
  principalType: string;
  principalId: string;
  cardId: string | null;
  studentId: string | null;
}
export interface StudentInput {
  studentCode: string;
  fullName: string;
  dateOfBirth: string;
  gender: string;
  className: string;
  faculty: string;
  email: string;
  phoneNumber: string;
}
export interface Student extends StudentInput {
  id: string;
  status: string;
  profileVersion: number;
  photoContentType: string | null;
}
export interface Card {
  id: string;
  cardId: string;
  studentId: string;
  status: string;
  publicKeyFingerprint: string | null;
  appletAid: string;
  syncedProfileVersion: number;
  profileSyncRequired: boolean;
  expiredAt: string | null;
}
export interface StudentRow {
  student: Student;
  cards: Card[];
}
export interface CardRow {
  card: Card;
  student: Student;
  issuedAt: string | null;
}
export interface Issuance {
  id: string;
  status: string;
  expiresAt: string;
  card: Card;
  student: Student;
  profileTlvBase64: string;
  originalPhotoUrl: string;
}
export interface EquipmentInput {
  equipmentCode: string;
  categoryId: string;
  name: string;
  description: string;
  serialNumber: string;
  replacementValue: number;
  physicalCondition: string;
}
export interface Equipment extends EquipmentInput {
  id: string;
  status: string;
}
export interface Category {
  id: string;
  name: string;
  description: string;
  status: string;
}
export interface BorrowRequest {
  id: string;
  studentId: string;
  cardId: string;
  equipmentId: string;
  reason: string;
  expectedBorrowAt: string;
  expectedReturnAt: string;
  status: string;
  reservationExpiresAt: string | null;
  rejectionReason: string | null;
}
export interface BorrowRecord {
  id: string;
  requestId: string;
  studentId: string;
  equipmentId: string;
  borrowedAt: string;
  dueAt: string;
  returnedAt: string | null;
  conditionBefore: string;
  conditionAfter: string | null;
  status: string;
}
export interface BorrowRow {
  request: BorrowRequest;
  student: Student;
  equipment: Equipment;
}
export interface RecordRow {
  record: BorrowRecord;
  student: Student;
  equipment: Equipment;
}
export interface ReturnRequest {
  id: string;
  borrowId: string;
  status: string;
  requestedAt: string;
  inspectedAt: string | null;
  inspectedCondition: string | null;
  exceptional: boolean;
  exceptionReason: string | null;
}
export interface ReturnRow {
  returned: ReturnRequest;
  borrow: RecordRow;
  overdueDays: number;
  overdueFeeEstimate: number | null;
}
export interface Violation {
  id: string;
  borrowId: string;
  type: string;
  description: string;
  overdueDays: number;
  compensationFee: number;
  appliedRate: number;
  paymentStatus: string;
  paidAt: string | null;
}
export interface ViolationRow {
  violation: Violation;
  borrow: RecordRow;
  createdAt: string;
}
export interface Eligibility {
  eligible: boolean;
  reasons: string[];
  currentlyBorrowed: number;
  reserved: number;
  maximum: number;
}
export interface BorrowDetail {
  borrow: BorrowRow;
  card: Card;
  eligibility: Eligibility;
  unpaidViolations: Page<Violation>;
}
export interface Audit {
  studentId: string | null;
  equipmentId: string | null;
  businessRequestId: string | null;
  beforeState: string | null;
  afterState: string | null;
  note: string | null;
  id: string;
  actorType: string;
  actorId: string;
  action: string;
  entityType: string;
  entityId: string;
  result: string;
  requestId: string;
  createdAt: string;
}
export interface Setting {
  key: string;
  value: string;
  description: string;
}
export interface Overview {
  workflow: {
    students: number;
    activeCards: number;
    available: number;
    reserved: number;
    borrowed: number;
    pendingBorrowRequests: number;
    pendingReturnRequests: number;
    overdue: number;
    unpaidCompensation: number;
  };
  activeStudents: number;
  cards: number;
  pendingCards: number;
  lockedCards: number;
  equipment: number;
  maintenance: number;
  unpaidViolations: number;
}
export interface AgentReader {
  appletStatus?: string | null;
  checkedAt?: string | null;
  ready?: boolean;
  name: string;
  present: boolean;
}
export interface Agent {
  trusted?: boolean;
  name?: string;
  deviceId?: string;
  registrationStatus?: string;
  credentialExpiresAt?: string;
  registeredAt?: string;
  registeredBy?: string;
  revokedAt?: string;
  id: string;
  expiresAt: string;
  lastSeenAt: string | null;
  connected: boolean;
  readers: AgentReader[];
}
export interface Job {
  id: string;
  operation: string;
  targetId: string | null;
  reader: string;
  status: string;
  stage: string;
  expiresAt: string;
  cardLabel: string | null;
  fingerprint: string | null;
  resultJson: string | null;
}
export interface Pairing {
  id: string;
  code: string;
  expiresAt: string;
}
export interface Proof {
  id: string;
  purpose: string;
  targetId: string;
  expiresAt: string;
}
export interface HandoverConfirmation {
  physicallyChecked: boolean;
  note: string;
}
export interface ReturnConfirmation {
  physicallyChecked: boolean;
  condition: string;
  repairFee: number | null;
  note: string;
  exceptionReason: string | null;
}
