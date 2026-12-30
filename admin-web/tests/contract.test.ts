import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { parse } from "@babel/parser";
import type { TSInterfaceDeclaration } from "@babel/types";
import { it, expect } from "vitest";
const api = JSON.parse(
  readFileSync(resolve("../docs/OPENAPI_ADMIN_CONFIRMATION.json"), "utf8"),
);
it("typed client DTO fields match independently exported live Backend OpenAPI", () => {
  const source = parse(readFileSync(resolve("src/api/types.ts"), "utf8"), {
    sourceType: "module",
    plugins: ["typescript"],
  });
  const interfaces = new Map<string, TSInterfaceDeclaration>();
  for (const statement of source.program.body) {
    const declaration =
      statement.type === "ExportNamedDeclaration"
        ? statement.declaration
        : statement;
    if (declaration?.type === "TSInterfaceDeclaration")
      interfaces.set(declaration.id.name, declaration);
  }
  const fields = (name: string): string[] => {
    const node = interfaces.get(name);
    if (!node) throw new Error("Unknown DTO " + name);
    return [
      ...node.body.body.map((member) =>
        member.type === "TSPropertySignature" &&
        member.key.type === "Identifier"
          ? member.key.name
          : "",
      ),
      ...(node.extends ?? []).flatMap((parent) =>
        parent.expression.type === "Identifier"
          ? fields(parent.expression.name)
          : [],
      ),
    ].sort();
  };
  const mappings: Record<string, string> = {
    StudentInput: "student.StudentService.Input",
    Student: "student.StudentService.View",
    Session: "auth.AuthService.SessionView",
    Actor: "auth.Actor",
    Card: "card.CardService.CardView",
    Issuance: "card.CardService.IssuanceView",
    EquipmentInput: "equipment.EquipmentService.Input",
    Equipment: "equipment.EquipmentService.View",
    Category: "equipment.EquipmentService.CategoryView",
    BorrowRequest: "borrowing.WorkflowViews.RequestView",
    BorrowRecord: "borrowing.WorkflowViews.RecordView",
    ReturnRequest: "borrowing.WorkflowViews.ReturnView",
    Violation: "violation.ViolationService.View",
    Audit: "dashboard.DashboardService.AuditView",
    Setting: "dashboard.DashboardService.Setting",
    Overview: "dashboard.AdminReadModels.Overview",
    StudentRow: "dashboard.AdminReadModels.StudentRow",
    CardRow: "dashboard.AdminReadModels.CardRow",
    BorrowRow: "dashboard.AdminReadModels.BorrowRow",
    RecordRow: "dashboard.AdminReadModels.RecordRow",
    ReturnRow: "dashboard.AdminReadModels.ReturnRow",
    ViolationRow: "dashboard.AdminReadModels.ViolationRow",
    AgentReader: "agent.AgentService.ReaderView",
    Agent: "agent.AgentService.AgentView",
    Job: "agent.AgentService.JobView",
    Pairing: "agent.AgentService.Pairing",
    Proof: "dashboard.AdminReadModels.ProofView",
    ReturnConfirmation: "returning.ReturnService.Confirmation",
    HandoverConfirmation: "borrowing.BorrowService.Confirmation",
    Eligibility: "borrowing.EligibilityService.Eligibility",
    BorrowDetail: "dashboard.AdminReadModels.BorrowDetail",
  };
  for (const [name, schema] of Object.entries(mappings)) {
    const definition =
      api.components.schemas["vn.edu.smartcard.backend." + schema];
    expect(definition, name).toBeDefined();
    expect(fields(name), name).toEqual(
      Object.keys(definition.properties ?? {}).sort(),
    );
  }
});
it("administration read resources and scoped job operations exist in live OpenAPI", () => {
  for (const resource of [
    "students",
    "cards",
    "categories",
    "equipment",
    "borrow-requests",
    "borrow-records",
    "return-requests",
    "violations",
    "audit-logs",
  ])
    expect(api.paths[`/api/v1/admin/views/${resource}`]?.get).toBeDefined();
  expect(api.paths["/api/v1/admin/card-agents/{id}/jobs"]?.post).toBeDefined();
  expect(api.paths["/api/v1/agent/jobs/{id}/complete"]?.post).toBeDefined();
});
