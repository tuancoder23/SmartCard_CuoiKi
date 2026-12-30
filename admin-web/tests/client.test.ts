import { describe, it, expect, vi } from "vitest";
import { api, ApiError, query } from "../src/api/client";
import { session } from "../src/security/session";
const admin = {
  token: "test-memory-token",
  username: "test",
  principalId: "test-id",
  expiresAt: new Date(Date.now() + 60000).toISOString(),
};
describe("HTTP contract and credential handling", () => {
  it("keeps a new session when an old request returns 401", async () => {
    session.set(admin);
    let complete!: (response: Response) => void;
    vi.stubGlobal("fetch", vi.fn(() => new Promise<Response>((resolve) => { complete = resolve; })));
    const request = api("/auth/me");
    session.set({ ...admin, token: "new-memory-session" });
    complete(new Response('{"code":"SESSION_INVALID"}', { status: 401 }));
    await expect(request).rejects.toBeInstanceOf(ApiError);
    expect(session.get()?.token).toBe("new-memory-session");
  });
  it("uses the Authorization header and does not put token in URLs or browser storage", async () => {
    session.set(admin);
    const storage = vi.spyOn(Storage.prototype, "setItem");
    const fetch = vi.fn().mockResolvedValue(new Response('{"items":[]}'));
    vi.stubGlobal("fetch", fetch);
    await api("/admin/students");
    const [url, options] = fetch.mock.calls[0];
    expect(url).toBe("/api/v1/admin/students");
    expect(options.headers.Authorization).toBe("Bearer test-memory-token");
    expect(options.credentials).toBe("omit");
    expect(storage).not.toHaveBeenCalled();
  });
  it("clears the session on 401 and displays a Vietnamese error", async () => {
    session.set(admin);
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response('{"code":"SESSION_INVALID"}', { status: 401 }),
        ),
    );
    await expect(api("/auth/me")).rejects.toThrow("Phiên làm việc đã hết hạn");
    expect(session.get()).toBeNull();
  });
  it.each([403, 404, 409, 429, 500])(
    "maps HTTP %s without displaying stack traces",
    async (status) => {
      vi.stubGlobal(
        "fetch",
        vi
          .fn()
          .mockResolvedValue(
            new Response(
              '{"code":"UNKNOWN","message":"server stack trace and secret"}',
              { status },
            ),
          ),
      );
      try {
        await api("/admin/equipment");
        expect.fail();
      } catch (e) {
        expect(e).toBeInstanceOf(ApiError);
        expect((e as Error).message).not.toContain("secret");
        expect((e as Error).message).not.toContain("stack");
      }
    },
  );
  it("does not retry a conflicting mutation", async () => {
    const fetch = vi
      .fn()
      .mockResolvedValue(
        new Response('{"code":"STATE_CONFLICT"}', { status: 409 }),
      );
    vi.stubGlobal("fetch", fetch);
    await expect(
      api("/admin/borrow-requests/id/approve", { method: "POST" }),
    ).rejects.toBeInstanceOf(ApiError);
    expect(fetch).toHaveBeenCalledTimes(1);
  });
  it("leaves multipart boundary generation to the browser", async () => {
    const fetch = vi.fn().mockResolvedValue(new Response("{}"));
    vi.stubGlobal("fetch", fetch);
    const form = new FormData();
    form.append("file", new Blob(["image"]), "photo.png");
    await api("/admin/students/id/photo", { method: "POST", body: form });
    expect(fetch.mock.calls[0][1].headers["Content-Type"]).toBeUndefined();
  });
  it("encodes filters independently without including empty filters", () => {
    expect(query({ search: "An & Bình", status: "", page: 2 })).toBe(
      "?search=An+%26+B%C3%ACnh&page=2",
    );
  });
  it("expires in memory without a reload", () => {
    vi.useFakeTimers();
    session.set({
      ...admin,
      expiresAt: new Date(Date.now() + 1000).toISOString(),
    });
    vi.advanceTimersByTime(1001);
    expect(session.get()).toBeNull();
    vi.useRealTimers();
  });
});
