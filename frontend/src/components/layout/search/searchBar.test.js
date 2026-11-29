import React from "react";
import { render, fireEvent, act } from "@testing-library/react";
import { IntlProvider } from "react-intl";
import SearchBar from "./searchBar";
import { ConfigurationContext } from "../Layout";
import enMessages from "../../../languages/en.json";
import * as Utils from "../../utils/Utils";

jest.mock("../../utils/Utils", () => ({
  getFromOpenElisServer: jest.fn(),
}));

const mockGet = Utils.getFromOpenElisServer;

const renderSearchBar = (props = {}) =>
  render(
    <IntlProvider locale="en" messages={enMessages}>
      <ConfigurationContext.Provider value={{ configurationProperties: {} }}>
        <SearchBar {...props} />
      </ConfigurationContext.Provider>
    </IntlProvider>,
  );

describe("SearchBar quick search (Phase 4)", () => {
  beforeEach(() => {
    jest.useFakeTimers();
    jest.clearAllMocks();
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  test("typing 'ram sharma' quickly makes 1 encoded request after 300ms", () => {
    mockGet.mockImplementation((url, cb) => {
      cb({
        items: [
          {
            patientID: "1",
            firstName: "Ram",
            lastName: "Sharma",
            gender: "U",
          },
        ],
        hasMore: true,
      });
    });

    const { container } = renderSearchBar({
      id: "searchItem-desktop",
      autoFocus: false,
    });
    const input = container.querySelector("#searchItem-desktop");
    expect(input).toBeTruthy();

    act(() => {
      fireEvent.change(input, { target: { value: "r" } });
      fireEvent.change(input, { target: { value: "ra" } });
      fireEvent.change(input, { target: { value: "ram" } });
      fireEvent.change(input, { target: { value: "ram " } });
      fireEvent.change(input, { target: { value: "ram sharma" } });
    });

    expect(mockGet).not.toHaveBeenCalled();

    act(() => {
      jest.advanceTimersByTime(300);
    });

    expect(mockGet).toHaveBeenCalledTimes(1);
    expect(mockGet.mock.calls[0][0]).toBe(
      "/rest/patient-search/quick?q=ram%20sharma&limit=20",
    );
    expect(container.textContent).toContain("Ram Sharma");
    expect(container.textContent).toContain("Unknown");
    expect(container.textContent).toContain("Showing first 1");
  });

  test("ignores stale response when a newer search completes first", () => {
    const callbacks = [];
    mockGet.mockImplementation((url, cb, signal) => {
      callbacks.push({ url, cb, signal });
    });

    const { container } = renderSearchBar({ id: "searchItem-test" });
    const input = container.querySelector("#searchItem-test");

    act(() => {
      fireEvent.change(input, { target: { value: "ram" } });
      jest.advanceTimersByTime(300);
    });
    expect(callbacks.length).toBe(1);

    act(() => {
      fireEvent.change(input, { target: { value: "sita" } });
      jest.advanceTimersByTime(300);
    });
    expect(callbacks.length).toBe(2);
    expect(callbacks[0].signal.aborted).toBe(true);

    // Newer response arrives
    act(() => {
      callbacks[1].cb({
        items: [
          { patientID: "2", firstName: "Sita", lastName: "Rai", gender: "F" },
        ],
        hasMore: false,
      });
    });
    expect(container.textContent).toContain("Sita Rai");

    // Stale response arrives late — must be ignored
    act(() => {
      callbacks[0].cb({
        items: [
          { patientID: "1", firstName: "Ram", lastName: "Old", gender: "M" },
        ],
        hasMore: false,
      });
    });
    expect(container.textContent).toContain("Sita Rai");
    expect(container.textContent).not.toContain("Ram Old");
  });

  test("clearing during an in-flight request leaves dropdown empty", () => {
    let pendingCb = null;
    mockGet.mockImplementation((url, cb) => {
      pendingCb = cb;
    });

    const { container } = renderSearchBar({ id: "searchItem-clear" });
    const input = container.querySelector("#searchItem-clear");

    act(() => {
      fireEvent.change(input, { target: { value: "ram" } });
      jest.advanceTimersByTime(300);
    });
    expect(pendingCb).toBeTruthy();

    // Clear input before response arrives
    act(() => {
      fireEvent.change(input, { target: { value: "" } });
    });

    // Late response arrives after clear
    act(() => {
      pendingCb({
        items: [
          { patientID: "1", firstName: "Ram", lastName: "Sharma", gender: "M" },
        ],
        hasMore: false,
      });
    });

    expect(container.querySelector(".patients")).toBeNull();
  });
});
