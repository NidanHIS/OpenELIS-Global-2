import React from "react";
import { render, fireEvent, act } from "@testing-library/react";
import { IntlProvider } from "react-intl";
import HomeDashBoard from "./Dashboard";
import UserSessionDetailsContext from "../../UserSessionDetailsContext";
import { NotificationContext } from "../layout/Layout";
import enMessages from "../../languages/en.json";
import * as Utils from "../utils/Utils.js";

jest.mock("../utils/Utils.js", () => ({
  getFromOpenElisServer: jest.fn(),
  getFromOpenElisServerV2: jest.fn(),
  convertAlphaNumLabNumForDisplay: (v: string) => v,
  hasRole: () => true,
  Roles: { GLOBAL_ADMIN: "Global Administrator" },
}));

const mockGet = Utils.getFromOpenElisServer as jest.Mock;
const mockGetV2 = Utils.getFromOpenElisServerV2 as jest.Mock;

const renderDashboard = (initialTile: any = null) =>
  render(
    <IntlProvider locale="en" messages={enMessages}>
      <UserSessionDetailsContext.Provider
        value={{ userSessionDetails: { roles: ["Global Administrator"] } }}
      >
        <NotificationContext.Provider
          value={{
            notificationVisible: false,
            setNotificationVisible: jest.fn(),
            addNotification: jest.fn(),
          }}
        >
          <HomeDashBoard initialTile={initialTile} />
        </NotificationContext.Provider>
      </UserSessionDetailsContext.Provider>
    </IntlProvider>,
  );

describe("HomeDashBoard right-panel server-side paging & Today/Backlog (Phase 2)", () => {
  beforeEach(() => {
    jest.useFakeTimers();
    localStorage.clear();
    jest.clearAllMocks();

    mockGet.mockImplementation((url: string, cb: (res: any) => void) => {
      if (url === "/rest/home-dashboard/metrics") {
        cb({
          ordersInProgress: 5,
          ordersReadyForValidation: 3,
          ordersCompletedToday: 2,
          samplesToCollect: 4,
        });
      } else if (url === "/rest/user-test-sections/ALL") {
        cb([]);
      } else {
        cb({ displayItems: [] });
      }
    });

    mockGetV2.mockImplementation((url: string) => {
      if (url.includes("/rest/home-dashboard/workflow-summary")) {
        return Promise.resolve({
          patientCount: 30,
          pendingResultCount: 18,
          pendingValidationCount: 9,
        });
      }
      if (
        url.includes("grouped-orders/paged") ||
        url.includes("validation-orders/paged")
      ) {
        return Promise.resolve({
          items: [
            {
              id: "1",
              labNumber: "ACC001",
              patientId: "P1",
              patientName: "Ram Sharma",
              orderDate: "11/23/2026",
              pendingResultCount: 1,
              pendingValidationCount: 0,
              testCount: 1,
              completed: false,
            },
          ],
          totalCount: 25,
          page: 1,
          pageSize: 10,
          totalPages: 3,
        });
      }
      return Promise.resolve({
        items: [],
        totalCount: 0,
        page: 1,
        pageSize: 10,
        totalPages: 0,
      });
    });
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  const rightPanelCalls = () =>
    mockGetV2.mock.calls
      .map((c) => String(c[0]))
      .filter(
        (u) =>
          u.includes("/rest/home-dashboard/grouped-orders/paged") ||
          u.includes("/rest/home-dashboard/validation-orders/paged"),
      );

  test("switching to Backlog calls grouped-orders/paged with dateTo", async () => {
    const { container } = renderDashboard();
    await act(async () => {
      await Promise.resolve();
    });

    const initialCalls = rightPanelCalls();
    expect(initialCalls.length).toBeGreaterThanOrEqual(1);
    expect(initialCalls[initialCalls.length - 1]).toContain("dateFrom=");

    mockGetV2.mockClear();
    const tabGroups = Array.from(
      container.querySelectorAll(".split-dashboard-tabs-group"),
    );
    const rightGroup = tabGroups.find((g) =>
      /samples collected/i.test(g.textContent || ""),
    );
    expect(rightGroup).toBeTruthy();
    const backlogBtn = Array.from(
      rightGroup!.querySelectorAll("button.dashboard-table-toggle-btn"),
    ).find((b) => /backlog/i.test(b.textContent || ""));
    expect(backlogBtn).toBeTruthy();

    await act(async () => {
      fireEvent.click(backlogBtn!);
      await Promise.resolve();
    });

    const calls = rightPanelCalls();
    expect(calls.length).toBe(1);
    expect(calls[0]).toContain("/rest/home-dashboard/grouped-orders/paged");
    expect(calls[0]).toContain("dateTo=");
    expect(calls[0]).not.toContain("dateFrom=");
  });

  test("typing 5 characters quickly causes 1 debounced request and page 2 keeps search", async () => {
    const { container } = renderDashboard();
    await act(async () => {
      await Promise.resolve();
    });

    mockGetV2.mockClear();
    const searchInput = container.querySelector(
      "#right-panel-search",
    ) as HTMLInputElement;
    expect(searchInput).toBeTruthy();

    act(() => {
      fireEvent.change(searchInput, { target: { value: "r" } });
      fireEvent.change(searchInput, { target: { value: "ra" } });
      fireEvent.change(searchInput, { target: { value: "ram" } });
      fireEvent.change(searchInput, { target: { value: "ram " } });
      fireEvent.change(searchInput, { target: { value: "ram s" } });
    });

    // Before 350ms debounce fires: 0 requests
    expect(rightPanelCalls().length).toBe(0);

    await act(async () => {
      jest.advanceTimersByTime(350);
      await Promise.resolve();
    });

    const searchCalls = rightPanelCalls();
    expect(searchCalls.length).toBe(1);
    expect(searchCalls[0]).toContain("search=ram+s");
    expect(searchCalls[0]).toContain("page=1");

    // Go to page 2 — must preserve search=ram+s
    mockGetV2.mockClear();
    const nextBtn = container.querySelector(
      ".split-panel--right .dashboard-pager__nav .cds--pagination-nav__list-item:last-child button",
    ) as HTMLButtonElement;
    expect(nextBtn).toBeTruthy();

    await act(async () => {
      fireEvent.click(nextBtn);
      await Promise.resolve();
    });

    const page2Calls = rightPanelCalls();
    expect(page2Calls.length).toBe(1);
    expect(page2Calls[0]).toContain("page=2");
    expect(page2Calls[0]).toContain("search=ram+s");
  });

  test("jump pager goes straight to a chosen page number and offers no full page list", async () => {
    const { container } = renderDashboard();
    await act(async () => {
      await Promise.resolve();
    });

    const pager = container.querySelector(
      ".split-panel--right .dashboard-pager",
    ) as HTMLElement;
    expect(pager).toBeTruthy();
    // totalCount 25 / pageSize 10 => pages 1..3 as buttons, range text shown
    expect(pager.textContent).toContain("1-10 of 25 items");
    expect(pager.querySelector(".cds--pagination__control")).toBeNull();

    mockGetV2.mockClear();
    const page3 = pager.querySelector(
      'button[data-page="3"]',
    ) as HTMLButtonElement;
    expect(page3).toBeTruthy();
    await act(async () => {
      fireEvent.click(page3);
      await Promise.resolve();
    });

    const calls = rightPanelCalls();
    expect(calls.length).toBe(1);
    expect(calls[0]).toContain("page=3");
  });

  test("validation tile page 2 still hits validation-orders/paged", async () => {
    const { container } = renderDashboard({
      title: "Orders Ready for Validation",
      subTitle: "Awaiting validation",
      type: "ORDERS_READY_FOR_VALIDATION",
      value: 3,
    });
    await act(async () => {
      await Promise.resolve();
    });

    let calls = rightPanelCalls();
    expect(calls.length).toBe(1);
    expect(calls[0]).toContain("/rest/home-dashboard/validation-orders/paged");
    expect(calls[0]).toContain("page=1");

    mockGetV2.mockClear();
    const nextBtn = container.querySelector(
      ".split-panel--right .dashboard-pager__nav .cds--pagination-nav__list-item:last-child button",
    ) as HTMLButtonElement;
    expect(nextBtn).toBeTruthy();

    await act(async () => {
      fireEvent.click(nextBtn);
      await Promise.resolve();
    });

    calls = rightPanelCalls();
    expect(calls.length).toBe(1);
    expect(calls[0]).toContain("/rest/home-dashboard/validation-orders/paged");
    expect(calls[0]).toContain("page=2");
  });

  test("summary strip shows only Pending Results, Awaiting Validation, Total Patients and Completed Orders", async () => {
    const { container } = renderDashboard();
    await act(async () => {
      await Promise.resolve();
    });

    const pills = Array.from(
      container.querySelectorAll(".split-summary-pill"),
    ).map((p) => [
      p.querySelector(".split-summary-label")?.textContent,
      p.querySelector(".split-summary-value")?.textContent,
    ]);

    expect(pills).toEqual([
      ["Pending Results", "18"],
      ["Awaiting Validation", "9"],
      ["Total Patients", "30"],
      ["Completed Orders", "2"],
    ]);
  });

  test("mount fires exactly 1 left request and 1 workflow-summary request (Phase 3)", async () => {
    renderDashboard();
    await act(async () => {
      await Promise.resolve();
    });

    const allV2Urls = mockGetV2.mock.calls.map((c) => String(c[0]));
    const leftCalls = allV2Urls.filter((u) =>
      u.includes("/rest/incoming-orders/paged"),
    );
    const summaryCalls = allV2Urls.filter((u) =>
      u.includes("/rest/home-dashboard/workflow-summary"),
    );
    expect(leftCalls.length).toBe(1);
    expect(summaryCalls.length).toBe(1);
    expect(summaryCalls[0]).toContain("dateFrom=");
  });

  test("left panel still fetches after Minimize and re-open sequence (Phase 3)", async () => {
    const { container } = renderDashboard({
      title: "Orders Completed Today",
      subTitle: "Completed",
      type: "ORDERS_COMPLETED_TODAY",
      value: 2,
    });
    await act(async () => {
      await Promise.resolve();
    });

    // Click Minimize icon on the single-panel view
    const minimizeWrapper = container.querySelector(
      ".tile-icon .icon-wrapper",
    ) as HTMLElement;
    expect(minimizeWrapper).toBeTruthy();

    await act(async () => {
      fireEvent.click(minimizeWrapper);
      await Promise.resolve();
    });

    // Now on tile grid: click "In Progress" tile to re-open split layout
    const tiles = Array.from(container.querySelectorAll(".dashboard-tile"));
    const inProgressTile = tiles.find((t) =>
      /in progress/i.test(t.textContent || ""),
    );
    expect(inProgressTile).toBeTruthy();

    await act(async () => {
      fireEvent.click(inProgressTile!);
      await Promise.resolve();
    });

    // Now switch to LEFT tab & Backlog — must still fetch!
    mockGetV2.mockClear();
    const tabGroups = Array.from(
      container.querySelectorAll(".split-dashboard-tabs-group"),
    );
    const leftGroup = tabGroups.find((g) =>
      /samples to collect/i.test(g.textContent || ""),
    );
    expect(leftGroup).toBeTruthy();
    const leftBacklogBtn = Array.from(
      leftGroup!.querySelectorAll("button.dashboard-table-toggle-btn"),
    ).find((b) => /backlog/i.test(b.textContent || ""));
    expect(leftBacklogBtn).toBeTruthy();

    await act(async () => {
      fireEvent.click(leftBacklogBtn!);
      await Promise.resolve();
    });

    const leftCalls = mockGetV2.mock.calls
      .map((c) => String(c[0]))
      .filter((u) => u.includes("/rest/incoming-orders/paged"));
    expect(leftCalls.length).toBe(1);
    expect(leftCalls[0]).toContain("dateTo=");
  });
});
