import { render, screen, waitFor } from "@testing-library/react";
import { it, expect, vi } from "vitest";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AgentSelection } from "../src/features/AgentPanel";
import AgentPanel from "../src/features/AgentPanel";
import { App as AntApp } from "antd";
import userEvent from "@testing-library/user-event";

it("copies the actual 43-character pairing code instead of the Agent id", async () => {
  const user=userEvent.setup();
  const copy=vi.spyOn(navigator.clipboard,"writeText").mockResolvedValue();
  const code="F".repeat(43);
  vi.stubGlobal("fetch",vi.fn(async (_url,options)=>new Response(JSON.stringify(options?.method==="POST"?{id:"7f96dc2f-example",code,expiresAt:new Date(Date.now()+120000).toISOString()}:[]))));
  render(<AntApp><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentPanel open onClose={vi.fn()}/>
  </QueryClientProvider></AntApp>);
  await user.click(screen.getByRole("button",{name:"Tạo mã ghép đôi một lần"}));
  await user.click(await screen.findByRole("button",{name:"Sao chép mã ghép đôi"}));
  expect(copy).toHaveBeenCalledWith(code);
});

it("does not copy an expired pairing code", async () => {
  const user=userEvent.setup();
  vi.stubGlobal("fetch",vi.fn(async (_url,options)=>new Response(JSON.stringify(options?.method==="POST"?{id:"id",code:"F".repeat(43),expiresAt:new Date(Date.now()-1000).toISOString()}:[]))));
  render(<AntApp><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentPanel open onClose={vi.fn()}/>
  </QueryClientProvider></AntApp>);
  await user.click(screen.getByRole("button",{name:"Tạo mã ghép đôi một lần"}));
  expect(await screen.findByRole("button",{name:"Sao chép mã ghép đôi"})).toBeDisabled();
});

it("explains missing Agent instead of leaving an empty selector", async () => {
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response("[]")));
  render(<QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentSelection onChange={vi.fn()} />
  </QueryClientProvider>);
  expect(await screen.findByText(/Card Agent chưa kết nối/)).toBeInTheDocument();
});

it("invalidates a selected reader when its Agent goes offline", async () => {
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify([
    {id:"agent",connected:false,readers:[{name:"reader",present:true}]}
  ]))));
  const change=vi.fn();
  render(<QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentSelection agentId="agent" reader="reader" onChange={change}/>
  </QueryClientProvider>);
  await waitFor(()=>expect(change).toHaveBeenCalledWith("", ""));
});

it("automatically selects the only online Agent and reader with a card", async () => {
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify([
    {id:"single",connected:true,trusted:true,name:"Lab Agent",readers:[{name:"empty",present:false},{name:"present",present:true}]}
  ]))));
  const change=vi.fn();
  render(<QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentSelection onChange={change}/>
  </QueryClientProvider>);
  await waitFor(()=>expect(change).toHaveBeenCalledWith("single","present"));
});

it("keeps explicit choice when several Agents are online", async () => {
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify([
    {id:"first",connected:true,readers:[{name:"one",present:true}]},
    {id:"second",connected:true,readers:[{name:"two",present:true}]}
  ]))));
  const change=vi.fn();
  render(<QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentSelection onChange={change}/>
  </QueryClientProvider>);
  await screen.findByText("Chọn Agent đã kết nối");
  expect(change).not.toHaveBeenCalled();
});

it("shows revoked devices without reporting them online or allowing another revoke", async () => {
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(JSON.stringify([
    {id:"revoked-device",connected:false,trusted:true,name:"Revoked lab",deviceId:"public-device-id",registrationStatus:"REVOKED",readers:[],lastSeenAt:null}
  ]))));
  render(<AntApp><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
    <AgentPanel open onClose={vi.fn()}/>
  </QueryClientProvider></AntApp>);
  expect(await screen.findByText("Đã thu hồi")).toBeInTheDocument();
  expect(screen.getByText("public-device-id")).toBeInTheDocument();
  expect(screen.queryByRole("button",{name:"Thu hồi"})).not.toBeInTheDocument();
});
