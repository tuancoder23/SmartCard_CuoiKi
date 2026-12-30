import { test, expect } from "@playwright/test";
import { readFileSync, mkdirSync } from "node:fs";
import { resolve } from "node:path";
const fixture = JSON.parse(
  readFileSync(resolve("../.tools/phase4-fixture.json"), "utf8"),
) as {
  username: string;
  password: string;
  testSecret: string;
  backend: string;
};
test("Real Admin browser + JavaFX FXML → Backend/MySQL → Agent/shared Applet → borrow/return", async ({
  page,
  request,
}) => {
  const suffix = Date.now().toString().slice(-8),
    code = `WEB${suffix}`,
    equipmentName = `Máy chiếu ${suffix}`,
    categoryName = `Trình chiếu ${suffix}`;
  const ui = async (data: Record<string,unknown>) => {
    const r=await request.post('http://127.0.0.1:18769/ui',{headers:{'X-Test-Secret':fixture.testSecret},data});
    expect(r.status(), 'JavaFX control '+String(data.operation)+' '+String(data.id??'')).toBe(200);return r.json();
  };
  const idle=async()=>{await expect.poll(async()=>!(await ui({operation:'state'})).busy).toBe(true);};
  const click=async(id:string)=>{await idle();return ui({operation:'click',id});};
  const input=async(id:string,value:string)=>ui({operation:'input',id,value});
  const phase=async(value:string)=>{await expect.poll(async()=>(await ui({operation:'state'})).phase).toBe(value);await idle();};
  const nav=async(id:string)=>{await click(id);await idle();};
  const selected=async(navId:string)=>{await nav(navId);await click('reloadButton');await idle();await expect.poll(async()=>JSON.stringify((await ui({operation:'state'})).rows)).toContain(equipmentName);await ui({operation:'select',contains:equipmentName});};
  const sign=async()=>{await expect.poll(async()=>(await ui({operation:'state'})).windows).toBe(2);await input('transactionPin','000012');await click('signTransactionButton');await expect.poll(async()=>(await ui({operation:'state'})).windows).toBe(1);await phase('AUTHENTICATED');};
  const harness = async (body: Record<string,string>) => {
    if(body.operation==='pair'){const r=await request.post('http://127.0.0.1:18768/test-only',{headers:{'X-Test-Secret':fixture.testSecret},data:body});expect(r.status()).toBe(200);return r.json();}
    if(body.operation==='activate'){
      await click('refreshReadersButton');await idle();await click('connectButton');await phase('PIN_REQUIRED');
      await input('loginPin','123456');await click('loginButton');await phase('FIRST_CHANGE');
      expect((await ui({operation:'state'})).photoVisible).toBe(false);
      await ui({operation:'screenshot',name:'phase4-first-change'});
      await input('newPin','000012');await input('confirmPin','000012');await click('changePinButton');await phase('PIN_REQUIRED');
      expect((await ui({operation:'state'})).pinEmpty).toBe(true);
      await input('loginPin','000012');await click('loginButton');await phase('AUTHENTICATED');
      const state=await ui({operation:'state'});expect(state.profileName).toBe('Nguyễn Minh An');expect(state.profileCode).toContain(code);expect(state.photoVisible).toBe(true);
      await ui({operation:'screenshot',name:'phase4-dashboard'});await nav('navProfile');await ui({operation:'screenshot',name:'phase4-profile'});return {};
    }
    if(body.operation==='borrow'){
      await selected('navEquipment');await click('primaryAction');await expect.poll(async()=>(await ui({operation:'state'})).windows).toBe(2);
      await input('reasonField','Học thực hành qua giao diện JavaFX thật');const day=new Date();day.setDate(day.getDate()+2);await input('returnDate',day.toISOString().slice(0,10));await click('submitBorrowButton');await sign();await selected('navRequests');
      const row=(await ui({operation:'state'})).rows.find((r:any)=>r.cells.includes(equipmentName));expect(row.cells.join(' ')).toContain('Chờ duyệt');return {id:row.id};
    }
    if(body.operation==='handover-proof'){await selected('navRequests');await click('primaryAction');await sign();return {};}
    if(body.operation==='return'){await selected('navBorrows');await click('primaryAction');await sign();return {};}
    if(body.operation==='return-proof'){await selected('navReturns');await click('primaryAction');await sign();return {};}
    throw new Error('Unsupported UI test operation');
  };
  const pageErrors: string[] = [];
  page.on("pageerror", (error) => pageErrors.push(error.message));
  const go = async (name: string) => {
    await page.getByRole("menuitem", { name, exact: true }).click();
    await expect(
      page.getByRole("heading", {
        name:
          name === "Tổng quan"
            ? "Tổng quan hoạt động"
            : name === "Cài đặt"
              ? "Cài đặt hệ thống"
              : name,
        exact: true,
      }),
    ).toBeVisible();
  };
  await page.goto("/students");
  await expect(
    page.getByRole("heading", { name: "Đăng nhập hệ thống" }),
  ).toBeVisible();
  await page.getByLabel("Tên đăng nhập").fill(fixture.username);
  await page.getByLabel("Mật khẩu").fill(fixture.password);
  const login = page.waitForResponse(
    (r) =>
      r.url().endsWith("/admin/auth/login") && r.request().method() === "POST",
  );
  await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
  const auth = await (await login).json();
  expect(auth.role).toBe("ROLE_ADMIN");
  const adminGet = async (path: string) => {
    const r = await request.get(fixture.backend + "/admin" + path, {
      headers: { Authorization: `Bearer ${auth.token}` },
    });
    expect(r.status(), path).toBe(200);
    return r.json();
  };
  await expect(
    page.getByRole("heading", { name: "Tổng quan hoạt động" }),
  ).toBeVisible();
  await page.getByRole("button", { name: "Agent ngoại tuyến" }).click();
  await page.getByRole("button", { name: "Tạo mã ghép đôi một lần" }).click();
  const codeInput = page.getByLabel("Mã ghép đôi Agent");
  await expect(codeInput).toBeVisible();
  await harness({ operation: "pair", code: await codeInput.inputValue() });
  await expect(page.getByText("Đang kết nối", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Đóng", exact: true }).click();
  await go("Quản lý sinh viên");
  await page.getByRole("button", { name: "Thêm sinh viên" }).click();
  for (const [label, value] of Object.entries({
    "Mã sinh viên": code,
    "Họ và tên": "Nguyễn Minh An",
    Lớp: "CNTT01",
    Khoa: "Công nghệ thông tin",
    Email: `${code}@example.edu.vn`,
    "Số điện thoại": "0901234567",
    "Ngày sinh": "2004-02-29",
  }))
    await page.getByLabel(label, { exact: true }).fill(value);
  await page.getByLabel("Giới tính", { exact: true }).click();
  await page.getByText("Nam", { exact: true }).last().click();
  const png = readFileSync(resolve("../student-desktop/src/test/resources/avatar.png"));
  await page
    .locator("input[type=file]")
    .setInputFiles({ name: "student.png", mimeType: "image/png", buffer: png });
  await page.getByRole("button", { name: "Lưu hồ sơ" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await page.getByLabel("Tìm kiếm", { exact: true }).fill(code);
  await page.getByLabel("Tìm kiếm", { exact: true }).press("Enter");
  const studentRow = page.getByRole("row").filter({ hasText: code });
  await expect(studentRow).toBeVisible();
  await studentRow.getByRole("button", { name: "Phát hành thẻ" }).click();
  await page.getByLabel("Máy Card Agent").click();
  await page
    .getByText(/^Agent [a-f0-9]{8}$/)
    .last()
    .click();
  await page.getByLabel("Reader", { exact: true }).click();
  await page
    .getByText("jCardSim TEST ONLY · Có thẻ", { exact: true })
    .last()
    .click();
  await page
    .getByRole("button", { name: "Tạo phiên phát hành từ Backend" })
    .click();
  await page.getByRole("button", { name: "Cá nhân hóa thẻ qua Agent" }).click();
  await page
    .getByRole("button", { name: "Bắt đầu ghi thẻ", exact: true })
    .click();
  await expect(
    page.getByText("Đã ghi thẻ và đăng ký khóa — chờ xác thực lần đầu"),
  ).toBeVisible();
  expect(await page.locator("input[type=password]").count()).toBe(0);
  await harness({ operation: "activate" });
  await page.getByRole("button", { name: "Đóng", exact: true }).click();
  await go("Quản lý Smart Card");
  await page.getByLabel("Tìm kiếm", { exact: true }).fill(code);
  await page.getByLabel("Tìm kiếm", { exact: true }).press("Enter");
  await expect(
    page
      .getByRole("row")
      .filter({ hasText: code })
      .getByText("Đang hoạt động", { exact: true }),
  ).toBeVisible();
  await go("Danh mục thiết bị");
  await page.getByRole("button", { name: "Thêm danh mục" }).click();
  await page.getByLabel("Tên danh mục", { exact: true }).fill(categoryName);
  await page.getByRole("button", { name: "Lưu danh mục" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await go("Quản lý thiết bị");
  await page.getByRole("button", { name: "Thêm thiết bị" }).click();
  await page.getByLabel("Mã thiết bị", { exact: true }).fill(`EQ${suffix}`);
  await page.getByLabel("Tên thiết bị", { exact: true }).fill(equipmentName);
  await page.getByLabel("Số serial", { exact: true }).fill(`SERIAL${suffix}`);
  await page.getByLabel("Danh mục", { exact: true }).click();
  await page.getByText(categoryName, { exact: true }).last().click();
  await page
    .getByLabel("Giá trị thay thế (VND)", { exact: true })
    .fill("2000000");
  await page.getByRole("button", { name: "Lưu thiết bị" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  const equipment = (await adminGet(`/views/equipment?search=EQ${suffix}`))
    .items[0];
  expect(equipment.status).toBe("AVAILABLE");
  const borrow = await harness({
    operation: "borrow",
    equipmentId: equipment.id,
  });
  await go("Yêu cầu mượn");
  await page.getByLabel("Tìm kiếm", { exact: true }).fill(code);
  await page.getByLabel("Tìm kiếm", { exact: true }).press("Enter");
  let row = page.getByRole("row").filter({ hasText: equipmentName });
  await row.getByRole('button',{name:'Chi tiết',exact:true}).click();
  await expect(page.getByText('Đáp ứng điều kiện hiện tại',{exact:true})).toBeVisible();
  await expect(page.getByText('Bồi thường chưa thanh toán (0)',{exact:true})).toBeVisible();
  await page.getByRole('button',{name:'Đóng',exact:true}).click();
  await row.getByRole("button", { name: "Phê duyệt" }).click();
  await page.getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect(row.getByText("Đã duyệt / chờ bàn giao")).toBeVisible();
  await row.getByRole("button", { name: "Bàn giao", exact: true }).click();
  await expect(
    page.getByText("Đang chờ bằng chứng xác thực mới từ sinh viên"),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "Xác nhận đã kiểm tra thực tế" }),
  ).toBeDisabled();
  await harness({ operation: "handover-proof", requestId: borrow.id });
  await page
    .getByLabel("Bằng chứng giao dịch còn hạn", { exact: true })
    .click();
  await page.locator(".ant-select-item-option").last().click();
  await page
    .getByRole("button", { name: "Xác nhận đã kiểm tra thực tế" })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  const records = await adminGet(
    `/views/borrow-records?equipmentId=${equipment.id}`,
  );
  const record = records.items[0].record;
  expect(record.status).toBe("BORROWED");
  await harness({ operation: "return", borrowId: record.id });
  await go("Trả thiết bị");
  await page.getByLabel("Tìm kiếm", { exact: true }).fill(code);
  await page.getByLabel("Tìm kiếm", { exact: true }).press("Enter");
  row = page.getByRole("row").filter({ hasText: equipmentName });
  await row.getByRole("button", { name: "Kiểm tra và xác nhận trả" }).click();
  await harness({ operation: "return-proof", borrowId: record.id });
  await page
    .getByLabel("Bằng chứng giao dịch còn hạn", { exact: true })
    .click();
  await page.locator(".ant-select-item-option").last().click();
  await page
    .getByLabel("Tình trạng thực tế khi tiếp nhận", { exact: true })
    .click();
  await page.getByText("Hư hỏng", { exact: true }).last().click();
  await page
    .getByLabel("Chi phí sửa chữa đã xác nhận (VND)", { exact: true })
    .fill("50000");
  await page
    .getByRole("button", { name: "Xác nhận đã kiểm tra thực tế" })
    .click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  expect(
    (await adminGet(`/views/equipment?equipmentId=${equipment.id}`)).items[0]
      .status,
  ).toBe("MAINTENANCE");
  await go("Vi phạm và bồi thường");
  await page.getByLabel("Tìm kiếm", { exact: true }).fill(code);
  await page.getByLabel("Tìm kiếm", { exact: true }).press("Enter");
  row = page.getByRole("row").filter({ hasText: equipmentName });
  await expect(row.getByText("Chưa thanh toán", { exact: true })).toBeVisible();
  await row.getByRole("button", { name: "Đã thanh toán", exact: true }).click();
  await page.getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect(
    row.getByText("Đã thanh toán", { exact: true }).first(),
  ).toBeVisible();
  await go("Lịch sử giao dịch");
  await page.getByLabel("Tìm kiếm", { exact: true }).fill(code);
  await page.getByLabel("Tìm kiếm", { exact: true }).press("Enter");
  await expect(
    page
      .getByRole("row")
      .filter({ hasText: equipmentName })
      .getByText("Đã trả", { exact: true }),
  ).toBeVisible();
  mkdirSync(resolve("../docs/screenshots"), { recursive: true });
  await expect(page.locator(".ant-message-notice")).toHaveCount(0);
  await page.screenshot({
    path: resolve("../docs/screenshots/phase4-admin-history.png"),
    fullPage: true,
  });
  await go("Tổng quan");
  await expect(
    page.getByRole("heading", { name: "Tổng quan hoạt động" }),
  ).toBeVisible();
  await expect(page.locator(".recharts-pie-sector").first()).toBeVisible();
  await page.screenshot({
    path: resolve("../docs/screenshots/phase4-admin-dashboard.png"),
    fullPage: true,
  });
  expect(
    await page.evaluate(() => ({
      local: Object.keys(localStorage),
      session: Object.keys(sessionStorage),
    })),
  ).toEqual({ local: [], session: [] });
  await go("Bàn giao thiết bị");
  await go("Nhật ký hệ thống");
  await expect(page.getByText("Không tải được dữ liệu")).toHaveCount(0);
  await go("Cài đặt");
  await expect(
    page.getByText("Số thiết bị tối đa mỗi sinh viên"),
  ).toBeVisible();
  await page.getByRole("button", { name: "Đăng xuất", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Đăng nhập hệ thống" }),
  ).toBeVisible();
  await selected('navHistory');expect(JSON.stringify((await ui({operation:'state'})).rows)).toContain('Đã trả');await ui({operation:'screenshot',name:'phase4-history'});
  await selected('navViolations');await ui({operation:'screenshot',name:'phase4-violations'});
  await ui({operation:'clickAsync',id:'detailButton'});await expect.poll(async()=>(await ui({operation:'state'})).windows).toBe(2);
  const removed=await request.post('http://127.0.0.1:18768/test-only',{headers:{'X-Test-Secret':fixture.testSecret},data:{operation:'presence',present:false}});expect(removed.ok()).toBeTruthy();await phase('WAITING');
  const locked=await ui({operation:'state'});expect(locked.profileName).toBe('');expect(locked.photoVisible).toBe(false);expect(locked.rows).toEqual([]);expect(locked.windows).toBe(1);await ui({operation:'screenshot',name:'phase4-card-removed'});
  const untrusted=await request.post('http://127.0.0.1:18769/ui',{data:{operation:'state'}});expect(untrusted.status()).toBe(403);
  expect(pageErrors).toEqual([]);
  const revoked = await request.get(fixture.backend + "/auth/me", {
    headers: { Authorization: `Bearer ${auth.token}` },
  });
  expect(revoked.status()).toBe(401);
});
