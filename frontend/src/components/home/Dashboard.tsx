import React from "react";
import {
  Tile,
  ClickableTile,
  Loading,
  Grid,
  Button,
  Column,
  ComposedModal,
  ModalHeader,
  ModalBody,
  ModalFooter,
  TextInput,
  DataTable,
  TableContainer,
  Table,
  TableHead,
  TableRow,
  TableHeader,
  TableBody,
  TableCell,
  Pagination,
  Link,
  Tab,
  Tabs,
  TabList,
  Tag,
} from "@carbon/react";
import "./Dashboard.css";
import { Minimize, Maximize, ArrowLeft, ArrowRight } from "@carbon/react/icons";
import { Copy, CheckmarkFilled, Printer } from "@carbon/icons-react";
import {
  useState,
  useEffect,
  useRef,
  useContext,
  useCallback,
  useMemo,
} from "react";
import config from "../../config.json";
import barcodeIcon from "./assets/barcode.png";
import resultIcon from "./assets/results.png";
import reportIcon from "./assets/report.png";
import validateIcon from "./assets/validate.png";
import {
  getFromOpenElisServer,
  getFromOpenElisServerV2,
  convertAlphaNumLabNumForDisplay,
  hasRole,
  Roles,
} from "../utils/Utils.js";
import { getFullPath } from "../utils/Navigation";
import { FormattedMessage, useIntl } from "react-intl";
import UserSessionDetailsContext from "../../UserSessionDetailsContext";
import { NotificationContext } from "../layout/Layout";
import { AlertDialog, NotificationKinds } from "../common/CustomNotification";

interface DashBoardProps {
  initialTile?: Tile | null;
}

interface Tile {
  title: string | JSX.Element;
  subTitle: string | JSX.Element;
  type: MetricType;
  value: number;
  id?: number;
}

type MetricType =
  | "ORDERS_IN_PROGRESS"
  | "ON_GOING_ORDERS"
  | "ORDERS_READY_FOR_VALIDATION"
  | "ORDERS_COMPLETED_TODAY"
  | "ORDERS_PATIALLY_COMPLETED_TODAY"
  | "ORDERS_ENTERED_BY_USER_TODAY"
  | "ORDERS_REJECTED_TODAY"
  | "UN_PRINTED_RESULTS"
  | "INCOMING_ORDERS"
  | "AVERAGE_TURN_AROUND_TIME"
  | "DELAYED_TURN_AROUND"
  | "ORDERS_FOR_USER"
  | "SAMPLES_TO_COLLECT"
  | "BACKLOG_TILE";

interface UserSessionDetails {
  userSessionDetails: any;
}

interface Notification {
  notificationVisible: any;
  setNotificationVisible: any;
  addNotification: any;
}

type PanelView = "ACTIVE" | "BACKLOG";

const HomeDashBoard: React.FC<DashBoardProps> = ({ initialTile = null }) => {
  const intl = useIntl();

  const [counts, setCounts] = useState({
    ordersInProgress: 0,
    ordersReadyForValidation: 0,
    ordersCompletedToday: 0,
    patiallyCompletedToday: 0,
    orderEnterdByUserToday: 0,
    ordersRejectedToday: 0,
    unPritendResults: 0,
    incomigOrders: 0,
    averageTurnAroudTime: 0,
    delayedTurnAround: 0,
    samplesToCollect: 0,
  });

  const [timeMetrics, setTimeMetrics] = useState({
    receptionToResult: 0,
    resultToValidation: 0,
    receptionToValidation: 0,
  });

  const [data, setData] = useState([]);
  const [incomingOrdersData, setIncomingOrdersData] = useState<any[]>([]);
  const [testSections, setTestSections] = useState([]);
  const [selectedTestSection, setSelectedTestSection] = useState("");
  const [loading, setLoading] = useState(true);

  const [rightQuery, setRightQuery] = useState<{
    view: PanelView;
    page: number;
    pageSize: number;
    search: string;
  }>(() => {
    let initialView: PanelView = "ACTIVE";
    try {
      const stored = localStorage.getItem("dashboard_right_panel");
      if (stored === "ACTIVE" || stored === "BACKLOG") {
        initialView = stored;
      }
    } catch {
      initialView = "ACTIVE";
    }
    return { view: initialView, page: 1, pageSize: 10, search: "" };
  });
  const rightPanelView = rightQuery.view;
  const rightPage = rightQuery.page;
  const rightPageSize = rightQuery.pageSize;
  const debouncedRightSearch = rightQuery.search;
  const setRightPanelView = useCallback((view: PanelView) => {
    setRightQuery((prev) =>
      prev.view === view && prev.page === 1 ? prev : { ...prev, view, page: 1 },
    );
  }, []);
  const setRightPage = useCallback((page: number) => {
    setRightQuery((prev) => (prev.page === page ? prev : { ...prev, page }));
  }, []);
  const setRightPageSize = useCallback((pageSize: number) => {
    setRightQuery((prev) =>
      prev.pageSize === pageSize ? prev : { ...prev, pageSize },
    );
  }, []);
  const [leftQuery, setLeftQuery] = useState<{
    view: PanelView;
    page: number;
    pageSize: number;
    search: string;
  }>(() => {
    let initialView: PanelView = "ACTIVE";
    try {
      const stored = localStorage.getItem("dashboard_left_panel");
      if (stored === "ACTIVE" || stored === "BACKLOG") {
        initialView = stored;
      }
    } catch {
      initialView = "ACTIVE";
    }
    return { view: initialView, page: 1, pageSize: 10, search: "" };
  });
  const leftPanelView = leftQuery.view;
  const leftPage = leftQuery.page;
  const leftPageSize = leftQuery.pageSize;
  const debouncedLeftSearch = leftQuery.search;
  const setLeftPanelView = useCallback((view: PanelView) => {
    setLeftQuery((prev) =>
      prev.view === view && prev.page === 1 ? prev : { ...prev, view, page: 1 },
    );
  }, []);
  const setLeftPage = useCallback((page: number) => {
    setLeftQuery((prev) => (prev.page === page ? prev : { ...prev, page }));
  }, []);
  const setLeftPageSize = useCallback((pageSize: number) => {
    setLeftQuery((prev) =>
      prev.pageSize === pageSize ? prev : { ...prev, pageSize },
    );
  }, []);
  const [workflowSummary, setWorkflowSummary] = useState<{
    orderCount: number;
    patientCount: number;
    pendingResultCount: number;
    pendingValidationCount: number;
    testCount: number;
  } | null>(null);
  const [nextPage, setNextPage] = useState(null);
  const [previousPage, setPreviousPage] = useState(null);
  const [pagination, setPagination] = useState(false);
  const [currentApiPage, setCurrentApiPage] = useState(null);
  const [totalApiPages, setTotalApiPages] = useState(null);

  const [selectedTile, setSelectedTile] = useState<Tile>(initialTile);

  const [rightSearch, setRightSearch] = useState("");
  const [leftSearch, setLeftSearch] = useState("");

  // ── LEFT PANEL SERVER-SIDE PAGINATION STATE ──────────────────────────────────
  // These drive the paginated /rest/incoming-orders/paged calls.
  // leftPage / leftPageSize are kept as the source of truth for what the
  // backend should return; the Carbon <Pagination> component reads them back.
  const [leftTotalCount, setLeftTotalCount] = useState(0);
  const [leftTotalPages, setLeftTotalPages] = useState(0);
  // Debounce ref: holds the setTimeout id so we can cancel on rapid keystrokes
  const leftSearchDebounceRef = useRef<ReturnType<typeof setTimeout> | null>(
    null,
  );
  // Track in-flight fetch sequence so stale responses are discarded
  const leftFetchSeq = useRef(0);

  // ── PAYWALL STATE ─────────────────────────────────────────────────────────────
  const [paywallCheckingId, setPaywallCheckingId] = useState<string | null>(
    null,
  );
  const [paywallBlockedOpen, setPaywallBlockedOpen] = useState(false);

  // ── RIGHT PANEL SERVER-SIDE PAGINATION STATE ─────────────────────────────────
  // Drives the paginated /rest/home-dashboard/grouped-orders/paged calls.
  // rightTotalCount is the server's total count of distinct samples — used as
  // totalItems in the Carbon <Pagination> component instead of the local array length.
  const [rightTotalCount, setRightTotalCount] = useState(0);
  const rightSearchDebounceRef = useRef<ReturnType<typeof setTimeout> | null>(
    null,
  );
  const [dashboardTab, setDashboardTab] = useState<"LEFT" | "RIGHT">(() => {
    try {
      const stored = localStorage.getItem("dashboard_tab");
      return (stored as "LEFT" | "RIGHT") || "RIGHT";
    } catch {
      return "RIGHT";
    }
  });

  useEffect(() => {
    try {
      localStorage.setItem("dashboard_right_panel", rightPanelView);
    } catch (e) {
      // Ignore local storage errors
    }
  }, [rightPanelView]);

  useEffect(() => {
    try {
      localStorage.setItem("dashboard_left_panel", leftPanelView);
    } catch (e) {
      // Ignore local storage errors
    }
  }, [leftPanelView]);

  useEffect(() => {
    try {
      localStorage.setItem("dashboard_tab", dashboardTab);
    } catch (e) {
      // Ignore local storage errors
    }
  }, [dashboardTab]);

  const componentMounted = useRef(true);
  const tileLoadSequence = useRef(0);
  const patientNameCache = useRef<Record<string, string>>({});

  const { userSessionDetails } = useContext(
    UserSessionDetailsContext,
  ) as UserSessionDetails;
  const { notificationVisible, setNotificationVisible, addNotification } =
    useContext(NotificationContext) as Notification;

  const isSplitLayout = (type?: MetricType | null) =>
    type === "ON_GOING_ORDERS" ||
    type === "ORDERS_IN_PROGRESS" ||
    type === "ORDERS_READY_FOR_VALIDATION";

  // -- DATA FETCHING --
  const usesInProgressView = (type?: MetricType | null) =>
    type === "ORDERS_IN_PROGRESS" || type === "ON_GOING_ORDERS";

  const getTileEndpoint = (tile: Tile): string => {
    if (tile.type === "AVERAGE_TURN_AROUND_TIME")
      return "/rest/home-dashboard/turn-around-time-metrics";
    if (tile.type === "ORDERS_FOR_USER")
      return `/rest/home-dashboard/ORDERS_FOR_USER?systemUserId=${tile.id}`;
    if (usesInProgressView(tile.type))
      return "/rest/home-dashboard/ORDERS-Grouped";
    if (tile.type === "ORDERS_READY_FOR_VALIDATION")
      return "/rest/home-dashboard/VALIDATION-Grouped";
    return `/rest/home-dashboard/${tile.type}`;
  };

  const getPagedTileEndpoint = (tile: Tile, targetPage: number): string => {
    const endpoint = getTileEndpoint(tile);
    const sep = endpoint.includes("?") ? "&" : "?";
    return `${endpoint}${sep}page=${targetPage}`;
  };

  useEffect(() => {
    setNextPage(null);
    setPreviousPage(null);
    setPagination(false);
  }, []);

  // Auto-land on "On Going Orders" as the default view
  useEffect(() => {
    if (selectedTile == null) {
      setSelectedTile({
        title: "On Going Orders",
        subTitle: (
          <FormattedMessage id="dashboard.in.progress.subtitle.label" />
        ),
        type: "ON_GOING_ORDERS",
        value: counts.ordersInProgress ?? 0,
      });
    }
  }, [counts.ordersInProgress]);

  // Single lifecycle effect managing componentMounted.
  useEffect(() => {
    componentMounted.current = true;
    return () => {
      componentMounted.current = false;
    };
  }, []);

  useEffect(() => {
    getFromOpenElisServer("/rest/home-dashboard/metrics", loadCount);
  }, []);

  useEffect(() => {
    if (selectedTile == null) return;
    if (isSplitLayout(selectedTile.type)) {
      setNextPage(null);
      setPreviousPage(null);
      setPagination(false);
      return;
    }
    const seq = ++tileLoadSequence.current;
    setNextPage(null);
    setPreviousPage(null);
    setPagination(false);
    setLoading(true);
    if (selectedTile.type === "AVERAGE_TURN_AROUND_TIME") {
      getFromOpenElisServer(getTileEndpoint(selectedTile), (d) =>
        loadTimeMetrics(d, seq),
      );
    } else {
      getFromOpenElisServer(getTileEndpoint(selectedTile), (res) =>
        loadData(res, false, seq),
      );
    }
  }, [selectedTile]);

  useEffect(() => {
    getFromOpenElisServer("/rest/user-test-sections/ALL", fetchTestSections);
  }, []);

  const prevSelectedTileTypeRef = useRef<MetricType | null>(null);
  useEffect(() => {
    const currentType = selectedTile?.type ?? null;
    if (
      prevSelectedTileTypeRef.current !== null &&
      prevSelectedTileTypeRef.current !== currentType
    ) {
      setRightSearch("");
      setLeftSearch("");
      setRightQuery((prev) => ({ ...prev, page: 1, search: "" }));
      setLeftQuery((prev) => ({ ...prev, page: 1, search: "" }));
      patientNameCache.current = {};
    }
    prevSelectedTileTypeRef.current = currentType;
  }, [selectedTile?.type]);

  // Debounce leftSearch by 350ms; update search + reset page to 1 in one state update.
  useEffect(() => {
    if (leftSearchDebounceRef.current) {
      clearTimeout(leftSearchDebounceRef.current);
    }
    leftSearchDebounceRef.current = setTimeout(() => {
      setLeftQuery((prev) =>
        prev.search === leftSearch
          ? prev
          : { ...prev, search: leftSearch, page: 1 },
      );
    }, 350);
    return () => {
      if (leftSearchDebounceRef.current) {
        clearTimeout(leftSearchDebounceRef.current);
      }
    };
  }, [leftSearch]);

  // Single reactive left-panel fetch.
  useEffect(() => {
    const controller = new AbortController();
    fetchIncomingOrdersPage(
      leftPage,
      leftPageSize,
      leftPanelView,
      debouncedLeftSearch,
      controller.signal,
    );
    return () => {
      controller.abort();
    };
  }, [leftPanelView, leftPage, leftPageSize, debouncedLeftSearch]);

  // Debounce rightSearch by 350ms; update search + reset page to 1 in one state update.
  useEffect(() => {
    if (rightSearchDebounceRef.current) {
      clearTimeout(rightSearchDebounceRef.current);
    }
    rightSearchDebounceRef.current = setTimeout(() => {
      setRightQuery((prev) =>
        prev.search === rightSearch
          ? prev
          : { ...prev, search: rightSearch, page: 1 },
      );
    }, 350);
    return () => {
      if (rightSearchDebounceRef.current) {
        clearTimeout(rightSearchDebounceRef.current);
      }
    };
  }, [rightSearch]);

  // Single reactive right-panel fetch for all split-layout tiles.
  useEffect(() => {
    if (!selectedTile || !isSplitLayout(selectedTile.type)) return;
    const controller = new AbortController();
    const seq = ++tileLoadSequence.current;
    const endpoint =
      selectedTile.type === "ORDERS_READY_FOR_VALIDATION"
        ? "/rest/home-dashboard/validation-orders/paged"
        : "/rest/home-dashboard/grouped-orders/paged";

    setLoading(true);
    fetchGroupedOrdersPage(
      rightPage,
      rightPageSize,
      seq,
      endpoint,
      debouncedRightSearch,
      rightPanelView,
      controller.signal,
    );

    return () => {
      controller.abort();
    };
  }, [
    selectedTile?.type,
    rightPanelView,
    rightPage,
    rightPageSize,
    debouncedRightSearch,
  ]);

  // Fetch full-dataset KPI summary for split-layout tiles on tile open or Today/Backlog change.
  useEffect(() => {
    if (!selectedTile || !isSplitLayout(selectedTile.type)) return;
    const controller = new AbortController();
    const now = new Date();
    const pad = (n: number) => String(n).padStart(2, "0");
    const todayIso = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
    const param =
      rightPanelView === "ACTIVE"
        ? `dateFrom=${todayIso}`
        : `dateTo=${todayIso}`;

    getFromOpenElisServerV2(
      `/rest/home-dashboard/workflow-summary?${param}`,
      controller.signal,
    )
      .then((res: any) => {
        if (!controller.signal.aborted && componentMounted.current && res) {
          setWorkflowSummary({
            orderCount: Number(res.orderCount) || 0,
            patientCount: Number(res.patientCount) || 0,
            pendingResultCount: Number(res.pendingResultCount) || 0,
            pendingValidationCount: Number(res.pendingValidationCount) || 0,
            testCount: Number(res.testCount) || 0,
          });
        }
      })
      .catch(() => {
        // ignore abort/network error
      });

    return () => {
      controller.abort();
    };
  }, [selectedTile?.type, rightPanelView]);

  const fetchTestSections = (res) => {
    setTestSections(res);
    hasRole(userSessionDetails, Roles.GLOBAL_ADMIN)
      ? setSelectedTestSection("all")
      : setSelectedTestSection(res[0]?.id);
  };

  const loadNextResultsPage = () => {
    const seq = ++tileLoadSequence.current;
    setLoading(true);
    getFromOpenElisServer(getPagedTileEndpoint(selectedTile, nextPage), (res) =>
      loadData(res, false, seq),
    );
  };

  const loadPreviousResultsPage = () => {
    const seq = ++tileLoadSequence.current;
    setLoading(true);
    getFromOpenElisServer(
      getPagedTileEndpoint(selectedTile, previousPage),
      (res) => loadData(res, false, seq),
    );
  };

  const loadCount = (d) => {
    if (componentMounted.current) {
      setCounts((prev) => ({
        ...d,
        samplesToCollect:
          prev.samplesToCollect > 0
            ? prev.samplesToCollect
            : d.samplesToCollect || 0,
      }));
      setLoading(false);
    }
  };

  // ── LEFT PANEL FETCH FUNCTION ─────────────────────────────────────────────────
  /**
   * Fetches a page of incoming orders from the new paginated backend endpoint.
   *
   * - "ACTIVE" view  → dateFrom = today midnight (orders received today)
   * - "BACKLOG" view → dateTo   = today midnight (orders received before today)
   * - search         → forwarded as-is to the backend
   *
   * Results replace incomingOrdersData. The Carbon <Pagination> component is
   * driven by leftTotalCount (total matching records on the server).
   */
  const fetchIncomingOrdersPage = (
    page: number,
    pageSize: number,
    panelView: PanelView,
    searchTerm: string,
    signal: AbortSignal | null = null,
  ) => {
    if (!componentMounted.current) return;

    const seq = ++leftFetchSeq.current;

    // Build today's midnight as an ISO date string (yyyy-MM-dd)
    const now = new Date();
    const pad = (n: number) => String(n).padStart(2, "0");
    const todayIso = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;

    const params = new URLSearchParams();
    params.set("page", String(page));
    params.set("pageSize", String(pageSize));

    if (panelView === "ACTIVE") {
      // Today: received >= midnight today
      params.set("dateFrom", todayIso);
    } else {
      // Backlog: received < midnight today
      params.set("dateTo", todayIso);
    }

    const trimmedSearch = searchTerm ? searchTerm.trim() : "";
    if (trimmedSearch) {
      params.set("search", trimmedSearch);
    }

    const url = `/rest/incoming-orders/paged?${params.toString()}`;

    getFromOpenElisServerV2(url, signal)
      .then((res: any) => {
        if (
          signal?.aborted ||
          !componentMounted.current ||
          seq !== leftFetchSeq.current
        )
          return;

        const raw: any[] = Array.isArray(res?.items) ? res.items : [];
        const list = raw.map((item: any) => {
          const rawName = String(item.patientName ?? "").trim();
          const formattedPatientName = rawName.includes(",")
            ? rawName
                .split(",")
                .map((s) => s.trim())
                .filter(Boolean)
                .reverse()
                .join(" ")
            : rawName;
          return {
            ...item,
            patientName: formattedPatientName,
            id: item.externalOrderNumber,
            received: item.receivedTimestamp
              ? new Date(item.receivedTimestamp).toLocaleString([], {
                  year: "numeric",
                  month: "short",
                  day: "numeric",
                  hour: "2-digit",
                  minute: "2-digit",
                })
              : "—",
            tests: item.testCount != null ? String(item.testCount) : "—",
            source: item.source ?? "—",
          };
        });

        setIncomingOrdersData(list);
        setLeftTotalCount(res?.totalCount ?? 0);
        setLeftTotalPages(res?.totalPages ?? 0);
        // Only update tile count when viewing unfiltered ACTIVE (Today) orders
        if (panelView === "ACTIVE" && !trimmedSearch) {
          setCounts((prev) => ({
            ...prev,
            samplesToCollect: res?.totalCount ?? 0,
          }));
        }
      })
      .catch(() => {
        // ignore abort/network error
      });
  };

  const hasPendingValidationField = (items = []) =>
    items.some((i) =>
      Object.prototype.hasOwnProperty.call(i ?? {}, "pendingValidationCount"),
    );

  const getGroupedItemKey = (item) => String(item?.labNumber ?? item?.id ?? "");

  const formatPatientName = (last?: string, first?: string, middle?: string) =>
    [first, middle, last]
      .map((v) => String(v ?? "").trim())
      .filter(Boolean)
      .join(" ");

  const getExactPatientSearchResult = (results = [], patientId = "") => {
    if (!Array.isArray(results) || results.length === 0) return null;
    const norm = String(patientId ?? "").trim();
    if (!norm) return results[0];
    return (
      results.find((r) => String(r?.nationalId ?? "").trim() === norm) ?? null
    );
  };

  const getPatientLookupKey = (item) => {
    const pid = String(item?.patientId ?? "").trim();
    if (pid) return `patientId:${pid}`;
    const ln = String(item?.labNumber ?? "").trim();
    if (ln) return `labNumber:${ln}`;
    return "";
  };

  const fetchPatientNameForItem = async (item) => {
    const pid = String(item?.patientId ?? "").trim();
    const ln = String(item?.labNumber ?? "").trim();
    if (ln) {
      const res = await getFromOpenElisServerV2(
        `/rest/patient-search-results?labNumber=${encodeURIComponent(ln)}&suppressExternalSearch=true`,
      );
      const r = getExactPatientSearchResult(res?.patientSearchResults, pid);
      const name = formatPatientName(r?.lastName, r?.firstName, r?.middleName);
      if (name) return name;
    }
    if (pid) {
      const res = await getFromOpenElisServerV2(
        `/rest/patient-search-results?nationalID=${encodeURIComponent(pid)}&suppressExternalSearch=true`,
      );
      const r = getExactPatientSearchResult(res?.patientSearchResults, pid);
      return formatPatientName(r?.lastName, r?.firstName, r?.middleName);
    }
    return "";
  };

  const enrichMissingPatientNames = async (
    displayItems = [],
    seq = tileLoadSequence.current,
  ) => {
    const missingKeys = Array.from(
      new Set(
        displayItems
          .filter(
            (item) =>
              !String(item?.patientName ?? "").trim() &&
              getPatientLookupKey(item) &&
              !Object.prototype.hasOwnProperty.call(
                patientNameCache.current,
                getPatientLookupKey(item),
              ),
          )
          .map((item) => getPatientLookupKey(item)),
      ),
    );
    if (missingKeys.length === 0) return;
    await Promise.all(
      displayItems
        .filter(
          (item) =>
            !String(item?.patientName ?? "").trim() &&
            missingKeys.includes(getPatientLookupKey(item)),
        )
        .map(async (item) => {
          const key = getPatientLookupKey(item);
          if (!key) return;
          try {
            patientNameCache.current[key] = await fetchPatientNameForItem(item);
          } catch {
            patientNameCache.current[key] = "";
          }
        }),
    );
    if (seq !== tileLoadSequence.current) return;
    setData((cur) =>
      cur.map((item) => {
        if (String(item?.patientName ?? "").trim()) return item;
        const name = patientNameCache.current[getPatientLookupKey(item)];
        return name ? { ...item, patientName: name } : item;
      }),
    );
  };

  const normalizeGroupedDisplayItems = (items = [], tileType?: MetricType) =>
    items.map((item) => {
      const prc = Number(item.pendingResultCount);
      const pvc = Number(item.pendingValidationCount);
      const tc = Number(item.testCount);
      const pendingResultCount = Number.isFinite(prc) ? prc : 0;
      const pendingValidationCount = Number.isFinite(pvc) ? pvc : 0;
      // Always trust the backend's testCount - it is the real total of ALL
      // analyses for the sample regardless of status. Only fall back to
      // prc+pvc if the backend didn't send a valid count.
      const testCount =
        Number.isFinite(tc) && tc > 0
          ? tc
          : pendingResultCount + pendingValidationCount;
      return {
        ...item,
        pendingResultCount,
        pendingValidationCount,
        testCount,
      };
    });

  const mergeGroupedDisplayItems = (pending = [], validation = []) => {
    const merged = new Map();
    normalizeGroupedDisplayItems(pending, "ORDERS_IN_PROGRESS").forEach(
      (item) => {
        const key = getGroupedItemKey(item);
        if (!key) return;
        merged.set(key, {
          ...item,
          id: item.id || key,
          pendingResultCount: Number(item.pendingResultCount) || 0,
          pendingValidationCount: Number(item.pendingValidationCount) || 0,
          testCount: Number(item.testCount) || 0,
        });
      },
    );
    normalizeGroupedDisplayItems(
      validation,
      "ORDERS_READY_FOR_VALIDATION",
    ).forEach((item) => {
      const key = getGroupedItemKey(item);
      if (!key) return;
      const ex = merged.get(key);
      const prc = Number(ex?.pendingResultCount) || 0;
      const pvc =
        (Number(ex?.pendingValidationCount) || 0) +
        (Number(item.pendingValidationCount) || 0);
      // Use the backend testCount from whichever side has it; fall back to prc+pvc.
      const tc = Number(ex?.testCount) || Number(item.testCount) || prc + pvc;
      merged.set(key, {
        ...ex,
        ...item,
        id: ex?.id || item.id || key,
        labNumber: ex?.labNumber || item.labNumber,
        orderDate: ex?.orderDate || item.orderDate,
        patientId: ex?.patientId || item.patientId,
        patientName: ex?.patientName || item.patientName,
        priority: ex?.priority || item.priority,
        testSection: ex?.testSection || item.testSection,
        pendingResultCount: prc,
        pendingValidationCount: pvc,
        testCount: tc,
      });
    });
    return Array.from(merged.values());
  };

  const fetchAllGroupedPages = async (endpoint: string) => {
    const first = await getFromOpenElisServerV2(endpoint);
    const all = Array.isArray(first?.displayItems)
      ? [...first.displayItems]
      : [];
    const totalPages = Number(first?.paging?.totalPages);
    const sep = endpoint.includes("?") ? "&" : "?";
    if (Number.isFinite(totalPages) && totalPages > 1) {
      for (let p = 2; p <= totalPages; p++) {
        const pg = await getFromOpenElisServerV2(`${endpoint}${sep}page=${p}`);
        if (Array.isArray(pg?.displayItems)) all.push(...pg.displayItems);
      }
    }
    return { ...first, displayItems: all };
  };

  /**
   * Fetches a single page of grouped orders from the new paginated endpoint.
   *
   * Used by both "On Going Orders" / "Orders In Progress" (grouped-orders/paged)
   * and "Orders Ready for Validation" (validation-orders/paged) tiles.
   * The server returns exactly one page of OrderDisplayBeans — no looping,
   * no session-based fake pagination.
   *
   * rightTotalCount is set from res.totalCount so the Carbon <Pagination>
   * component shows the correct total without loading all records.
   */
  const fetchGroupedOrdersPage = async (
    page: number,
    pageSize: number,
    seq: number,
    endpoint = "/rest/home-dashboard/grouped-orders/paged",
    search = "",
    panelView: PanelView = "ACTIVE",
    signal: AbortSignal | null = null,
  ) => {
    const now = new Date();
    const pad = (n: number) => String(n).padStart(2, "0");
    const todayIso = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;

    const params = new URLSearchParams();
    params.set("page", String(page));
    params.set("pageSize", String(pageSize));
    if (panelView === "ACTIVE") {
      params.set("dateFrom", todayIso);
    } else {
      params.set("dateTo", todayIso);
    }
    if (search && search.trim()) {
      params.set("search", search.trim());
    }
    const url = `${endpoint}?${params.toString()}`;

    try {
      const res: any = await getFromOpenElisServerV2(url, signal);
      if (signal?.aborted || seq !== tileLoadSequence.current) return;

      const items = Array.isArray(res?.items) ? res.items : [];
      setRightTotalCount(res?.totalCount ?? 0);
      // Wrap in the displayItems shape that loadData expects
      loadData({ displayItems: items }, true, seq);
    } catch {
      if (!signal?.aborted && seq === tileLoadSequence.current) {
        loadData({ displayItems: [] }, true, seq);
      }
    }
  };

  const loadData = (
    res,
    disableServerPaging = false,
    seq = tileLoadSequence.current,
  ) => {
    if (seq !== tileLoadSequence.current) return;
    const normalised = Array.isArray(res?.displayItems)
      ? normalizeGroupedDisplayItems(res.displayItems, selectedTile?.type)
      : [];
    if (normalised.length > 0) {
      setData(normalised);
      enrichMissingPatientNames(normalised, seq);
    } else {
      setData([]);
    }
    if (!disableServerPaging && res?.paging) {
      const { totalPages, currentPage } = res.paging;
      if (totalPages > 1) {
        setPagination(true);
        setCurrentApiPage(currentPage);
        setTotalApiPages(totalPages);
        setNextPage(
          parseInt(currentPage) < parseInt(totalPages)
            ? parseInt(currentPage) + 1
            : null,
        );
        setPreviousPage(
          parseInt(currentPage) > 1 ? parseInt(currentPage) - 1 : null,
        );
      }
    } else {
      setPagination(false);
      setCurrentApiPage(null);
      setTotalApiPages(null);
      setNextPage(null);
      setPreviousPage(null);
    }
    setLoading(false);
  };

  const loadTimeMetrics = (d, seq = tileLoadSequence.current) => {
    if (seq !== tileLoadSequence.current) return;
    setTimeMetrics(d);
    setLoading(false);
  };

  // -- TILE LIST --
  const tileList: Array<Tile> = [
    {
      title: <FormattedMessage id="dashboard.in.progress.label" />,
      subTitle: <FormattedMessage id="dashboard.in.progress.subtitle.label" />,
      type: "ORDERS_IN_PROGRESS",
      value: counts.ordersInProgress,
    },
    {
      title: (
        <FormattedMessage id="dashboard.validation.ready.subtitle.label" />
      ),
      subTitle: (
        <FormattedMessage id="dashboard.validation.ready.subtitle.label" />
      ),
      type: "ORDERS_READY_FOR_VALIDATION",
      value: counts.ordersReadyForValidation,
    },
    {
      title: <FormattedMessage id="dashboard.complete.orders.label" />,
      subTitle: <FormattedMessage id="dashboard.orders.subtitle.label" />,
      type: "ORDERS_COMPLETED_TODAY",
      value: counts.ordersCompletedToday,
    },
    {
      title: <FormattedMessage id="dashboard.samplesToCollect.label" />,
      subTitle: (
        <FormattedMessage id="dashboard.samplesToCollect.subtitle.label" />
      ),
      type: "SAMPLES_TO_COLLECT",
      value: counts.samplesToCollect ?? 0,
    },
    {
      title: "On Going Orders",
      subTitle: <FormattedMessage id="dashboard.in.progress.subtitle.label" />,
      type: "ON_GOING_ORDERS",
      value: counts.ordersInProgress ?? 0,
    },
  ];

  const averageTimeTileList: Array<Tile> = [
    {
      title: "Reception To Validation Average Time",
      subTitle: "Reception To Validation Average Time",
      type: "AVERAGE_TURN_AROUND_TIME",
      value: timeMetrics.receptionToValidation,
    },
    {
      title: "Reception To Result Average Time",
      subTitle: "Reception To Result Average Time",
      type: "AVERAGE_TURN_AROUND_TIME",
      value: timeMetrics.receptionToResult,
    },
    {
      title: "Result To Validation Average Time",
      subTitle: "Result To Validation Average Time",
      type: "AVERAGE_TURN_AROUND_TIME",
      value: timeMetrics.resultToValidation,
    },
  ];

  const tilesWithTabs = ["ORDERS_COMPLETED_TODAY", "ORDERS_FOR_USER"];

  // -- HANDLERS --
  const handleMinimizeClick = () => {
    setSelectedTile(null);
    hasRole(userSessionDetails, Roles.GLOBAL_ADMIN)
      ? setSelectedTestSection("all")
      : setSelectedTestSection(testSections[0]?.id);
  };

  const handleCollect = (externalOrderNumber: string) => {
    if (!externalOrderNumber) return;
    setPaywallCheckingId(externalOrderNumber);
    getFromOpenElisServerV2(
      `/rest/incoming-orders/${encodeURIComponent(externalOrderNumber)}/paywall-check`,
    )
      .then((data: any) => {
        setPaywallCheckingId(null);
        if (
          data &&
          data.blocked === true &&
          !hasRole(userSessionDetails, Roles.PAYWALL_ADMIN)
        ) {
          setPaywallBlockedOpen(true);
        } else {
          window.location.href = getFullPath(
            "/SamplePatientEntry?incomingOrderNumber=" +
              encodeURIComponent(externalOrderNumber),
          );
        }
      })
      .catch(() => {
        setPaywallCheckingId(null);
        // fail-open
        window.location.href = getFullPath(
          "/SamplePatientEntry?incomingOrderNumber=" +
            encodeURIComponent(externalOrderNumber),
        );
      });
  };

  /**
   * Paywall-aware navigation for the 4 right-panel action buttons.
   * Resolves patientGuid from the data array, calls /paywall-check,
   * then opens the target URL if allowed.
   */
  const handleAction = (
    patientGuid: string,
    targetUrl: string,
    newTab = false,
    labNumber?: string,
  ) => {
    if (!patientGuid) {
      // No guid — fail-open, just navigate
      if (newTab) {
        window.open(targetUrl, "_blank");
      } else {
        window.location.href = targetUrl;
      }
      return;
    }
    const paywallParams = new URLSearchParams({ patientUuid: patientGuid });
    if (labNumber) paywallParams.set("labNumber", labNumber);
    getFromOpenElisServerV2(
      `/rest/nidan/paywall/check?${paywallParams.toString()}`,
    )
      .then((pw: any) => {
        if (
          pw &&
          pw.blocked === true &&
          !hasRole(userSessionDetails, Roles.PAYWALL_ADMIN)
        ) {
          setPaywallBlockedOpen(true);
        } else {
          if (newTab) {
            window.open(targetUrl, "_blank");
          } else {
            window.location.href = targetUrl;
          }
        }
      })
      .catch(() => {
        // fail-open
        if (newTab) {
          window.open(targetUrl, "_blank");
        } else {
          window.location.href = targetUrl;
        }
      });
  };

  const handleMaximizeClick = (tile) => {
    if (tile?.type === "SAMPLES_TO_COLLECT") {
      window.location.href = getFullPath("/IncomingOrders");
      return;
    }
    if (tile?.type === "BACKLOG_TILE") {
      const ongoingTile = tileList.find((t) => t.type === "ON_GOING_ORDERS");
      if (ongoingTile) {
        setSelectedTile(ongoingTile);
        setRightPanelView("BACKLOG");
      }
      return;
    }
    if (
      testSections?.length > 0 ||
      hasRole(userSessionDetails, Roles.GLOBAL_ADMIN)
    ) {
      setSelectedTile(tile);
    } else {
      setNotificationVisible(true);
      addNotification({
        kind: NotificationKinds.warning,
        title: intl.formatMessage({ id: "accessDenied.title" }),
        message: intl.formatMessage({ id: "accessDenied.message" }),
      });
    }
  };

  const viewUserOrders = (row) => {
    const firstName = row.cells.find(
      (e) => e.info.header === "userFirstName",
    ).value;
    const lastName = row.cells.find(
      (e) => e.info.header === "userLastName",
    ).value;
    const value = row.cells.find(
      (e) => e.info.header === "countOfOrdersEntered",
    ).value;
    setSelectedTile({
      title: <FormattedMessage id="dashboard.user.orders.today.label" />,
      subTitle: `${firstName} ${lastName}`,
      type: "ORDERS_FOR_USER",
      value,
      id: row.id,
    });
  };

  // -- MEMOISED DATA --

  // Today = orderDate matches today's calendar date.
  // Backlog = orderDate is before today (any prior calendar day).
  // Derived purely from server data - no localStorage, no timers.
  const todayDateStr = useMemo(() => {
    const d = new Date();
    const mm = String(d.getMonth() + 1).padStart(2, "0");
    const dd = String(d.getDate()).padStart(2, "0");
    return `${mm}/${dd}/${d.getFullYear()}`;
  }, []);

  const isToday = useCallback(
    (orderDate?: string) => {
      if (!orderDate) return true; // no date -> show in Today so nothing is lost
      return orderDate.trim() === todayDateStr;
    },
    [todayDateStr],
  );

  const sectionFilteredData = useMemo(() => {
    return data.filter(
      (item) =>
        isToday(item.orderDate) &&
        (tilesWithTabs.includes(selectedTile?.type) &&
        selectedTestSection !== "all"
          ? item.testSection === selectedTestSection
          : true),
    );
  }, [data, selectedTile?.type, selectedTestSection, isToday]);

  const filteredRightData = useMemo(() => {
    const q = rightSearch.trim().toLowerCase();
    if (!q) return sectionFilteredData;
    return sectionFilteredData.filter((item) => {
      const pid = String(item.patientId ?? "").toLowerCase();
      const pname = String(item.patientName ?? "").toLowerCase();
      const raw = String(item.labNumber ?? "").toLowerCase();
      const fmt = item.labNumber
        ? convertAlphaNumLabNumForDisplay(String(item.labNumber)).toLowerCase()
        : "";
      return (
        pid.includes(q) ||
        pname.includes(q) ||
        raw.includes(q) ||
        fmt.includes(q)
      );
    });
  }, [sectionFilteredData, rightSearch]);

  const backlogTableData = useMemo(
    () =>
      data.filter(
        (item) =>
          !isToday(item.orderDate) &&
          (tilesWithTabs.includes(selectedTile?.type) &&
          selectedTestSection !== "all"
            ? item.testSection === selectedTestSection
            : true),
      ),
    [data, selectedTile?.type, selectedTestSection, isToday],
  );

  const filteredBacklogData = useMemo(() => {
    const q = rightSearch.trim().toLowerCase();
    if (!q) return backlogTableData;
    return backlogTableData.filter(
      (item) =>
        String(item.labNumber ?? "")
          .toLowerCase()
          .includes(q) ||
        String(item.patientName ?? "")
          .toLowerCase()
          .includes(q) ||
        String(item.patientId ?? "")
          .toLowerCase()
          .includes(q),
    );
  }, [backlogTableData, rightSearch]);

  // Workflow summary counters
  const workflowOrderCount = useMemo(
    () =>
      new Set(
        sectionFilteredData
          .map((i) => String(i.labNumber ?? i.id ?? ""))
          .filter(Boolean),
      ).size,
    [sectionFilteredData],
  );
  const workflowPatientCount = useMemo(
    () =>
      new Set(
        sectionFilteredData
          .map((i) => String(i.patientId ?? ""))
          .filter(Boolean),
      ).size,
    [sectionFilteredData],
  );
  const workflowPendingResultCount = useMemo(
    () =>
      sectionFilteredData.reduce(
        (t, i) => t + (Number(i.pendingResultCount) || 0),
        0,
      ),
    [sectionFilteredData],
  );
  const workflowPendingValidationCount = useMemo(
    () =>
      sectionFilteredData.reduce(
        (t, i) => t + (Number(i.pendingValidationCount) || 0),
        0,
      ),
    [sectionFilteredData],
  );
  const workflowTestCount = useMemo(
    () =>
      sectionFilteredData.reduce((t, i) => {
        const tc = Number(i.testCount);
        const prc = Number(i.pendingResultCount) || 0;
        const pvc = Number(i.pendingValidationCount) || 0;
        // Use testCount if it's a real positive number (covers both active and
        // completed orders now that the backend sets it correctly).
        // Fall back to prc+pvc for legacy data that may lack testCount.
        // No || 1 fallback - a 0 count is valid and should show as 0.
        return t + (Number.isFinite(tc) && tc > 0 ? tc : prc + pvc);
      }, 0),
    [sectionFilteredData],
  );

  const leftBacklogOrderCount = useMemo(
    () => backlogTableData.length,
    [backlogTableData],
  );
  const leftBacklogPatientCount = useMemo(
    () =>
      new Set(backlogTableData.map((item) => item.patientId).filter(Boolean))
        .size,
    [backlogTableData],
  );
  const isSplitView = isSplitLayout(selectedTile?.type);
  const leftBacklogSummaryCards = [
    {
      label: "Backlog Orders",
      value: isSplitView
        ? (workflowSummary?.orderCount ?? 0)
        : leftBacklogOrderCount,
      color: "#5f7fa3",
    },
    {
      label: "Patients in Backlog",
      value: isSplitView
        ? (workflowSummary?.patientCount ?? 0)
        : leftBacklogPatientCount,
      color: "#6c8b74",
    },
    {
      label: "Total Backlog Items",
      value: isSplitView
        ? (workflowSummary?.orderCount ?? 0)
        : leftBacklogOrderCount,
      color: "#7f7b96",
    },
  ];

  const summaryCards = [
    {
      label: intl.formatMessage({ id: "dashboard.in.progress.subtitle.label" }),
      value: isSplitView
        ? (workflowSummary?.pendingResultCount ?? 0)
        : workflowPendingResultCount,
      color: "#5f7fa3",
    },
    {
      label: intl.formatMessage({
        id: "dashboard.workflow.awaitingValidation",
      }),
      value: isSplitView
        ? (workflowSummary?.pendingValidationCount ?? 0)
        : workflowPendingValidationCount,
      color: "#5b8a8b",
    },
    {
      label: intl.formatMessage({ id: "dashboard.table.total" }),
      value: isSplitView
        ? (workflowSummary?.testCount ?? 0)
        : workflowTestCount,
      color: "#6d88a8",
    },
    {
      label: intl.formatMessage({ id: "dashboard.workflow.totalOrders" }),
      value: isSplitView
        ? (workflowSummary?.orderCount ?? 0)
        : workflowOrderCount,
      color: "#7f7b96",
    },
    {
      label: intl.formatMessage({ id: "dashboard.workflow.totalPatients" }),
      value: isSplitView
        ? (workflowSummary?.patientCount ?? 0)
        : workflowPatientCount,
      color: "#6c8b74",
    },
    {
      label: intl.formatMessage({ id: "dashboard.complete.orders.label" }),
      value: counts.ordersCompletedToday ?? 0,
      color: "#9a8366",
    },
  ];

  // -- TABLE HEADERS --
  const groupedOrderHeaders = [
    { key: "patientId", header: "Patient ID" },
    {
      key: "orderDate",
      header: <FormattedMessage id="sample.label.orderdate" />,
    },
    {
      key: "patientName",
      header: <FormattedMessage id="incomingOrders.table.patientName" />,
    },
    { key: "actions", header: "Actions" },
    { key: "labNumber", header: <FormattedMessage id="eorder.labNumber" /> },
    {
      key: "pendingResultCount",
      header: <FormattedMessage id="dashboard.table.pendingResult" />,
    },
    {
      key: "pendingValidationCount",
      header: <FormattedMessage id="dashboard.table.pendingValidation" />,
    },
    {
      key: "testCount",
      header: <FormattedMessage id="dashboard.table.total" />,
    },
  ];

  const orderHeaders = [
    { key: "patientId", header: "Patient ID" },
    {
      key: "orderDate",
      header: <FormattedMessage id="sample.label.orderdate" />,
    },
    {
      key: "patientName",
      header: <FormattedMessage id="incomingOrders.table.patientName" />,
    },
    { key: "actions", header: "Actions" },
    { key: "labNumber", header: <FormattedMessage id="eorder.labNumber" /> },
    { key: "testName", header: <FormattedMessage id="eorder.test.name" /> },
  ];

  const incomingOrderHeaders = [
    { key: "patientName", header: "Patient Name" },
    { key: "patientId", header: "Patient ID" },
    { key: "received", header: "Received" },
    { key: "tests", header: "Tests" },
    { key: "source", header: "Source" },
    { key: "actions", header: "Actions" },
  ];

  const userHeaders = [
    { key: "userFirstName", header: "First Name" },
    { key: "userLastName", header: "Last Name" },
    { key: "countOfOrdersEntered", header: "Orders Entered" },
  ];

  // -- CELL RENDERER --
  const renderCell = (cell, row) => {
    const rowPatientName =
      data.find((item) => String(item.id) === String(row.id))?.patientName ||
      "";
    const isInBacklog = false; // backlog is now date-derived, not id-tracked
    const isCompleted =
      data.find((item) => String(item.id) === String(row.id))?.completed ===
      true;

    if (cell.info.header === "labNumber" && cell.value) {
      return (
        <TableCell key={cell.id}>
          <div style={{ display: "flex", alignItems: "center" }}>
            <Button
              onClick={async () => {
                if ("clipboard" in navigator)
                  return await navigator.clipboard.writeText(cell.value);
                return document.execCommand("copy", true, cell.value);
              }}
              kind="ghost"
              iconDescription={intl.formatMessage({
                id: "instructions.copy.labnum",
              })}
              hasIconOnly
              renderIcon={Copy}
            />
            {isSplitLayout(selectedTile.type) ? (
              <Link
                style={{ color: "blue", cursor: "pointer" }}
                onClick={(e) => {
                  e.preventDefault();
                  const patientGuid =
                    data.find((item: any) => String(item.id) === String(row.id))
                      ?.patientGuid || "";
                  const targetUrl = usesInProgressView(selectedTile.type)
                    ? getFullPath(
                        "/result?type=order&doRange=false&accessionNumber=" +
                          cell.value,
                      )
                    : getFullPath(
                        "/validation?type=order&accessionNumber=" + cell.value,
                      );
                  handleAction(patientGuid, targetUrl, false, cell.value);
                }}
              >
                <u>{convertAlphaNumLabNumForDisplay(cell.value)}</u>
              </Link>
            ) : (
              <>{convertAlphaNumLabNumForDisplay(cell.value)}</>
            )}
            {isInBacklog && (
              <Tag type="red" size="sm" style={{ marginLeft: "0.5rem" }}>
                Backlog
              </Tag>
            )}
          </div>
        </TableCell>
      );
    } else if (cell.info.header === "patientId") {
      return (
        <TableCell key={cell.id}>
          {cell.value ? (
            <span className="dashboard-patient-id">{cell.value}</span>
          ) : (
            ""
          )}
        </TableCell>
      );
    } else if (cell.info.header === "patientName") {
      const rawName = String(cell.value || rowPatientName || "").trim();
      const displayName = rawName.includes(",")
        ? rawName
            .split(",")
            .map((s) => s.trim())
            .filter(Boolean)
            .reverse()
            .join(" ")
        : rawName;
      return <TableCell key={cell.id}>{displayName}</TableCell>;
    } else if (cell.info.header === "actions") {
      const accessionNumber = row.cells.find(
        (c) => c.info.header === "labNumber",
      )?.value;
      if (!accessionNumber) return <TableCell key={cell.id} />;
      const patientGuid =
        data.find((item) => String(item.id) === String(row.id))?.patientGuid ||
        "";
      const resultUrl = getFullPath(
        "/result?type=order&doRange=false&accessionNumber=" + accessionNumber,
      );
      const validationUrl = getFullPath(
        "/validation?type=order&accessionNumber=" + accessionNumber,
      );
      const reportUrl =
        config.serverBaseUrl +
        "/ReportPrint?report=patientCILNSP_vreduit&type=patient&accessionDirect=" +
        accessionNumber +
        "&highAccessionDirect=" +
        accessionNumber +
        "&dateOfBirthSearchValue=&selPatient=&referringSiteId=&referringSiteDepartmentId=&onlyResults=false&_onlyResults=on&dateType=RESULT_DATE&lowerDateRange=&upperDateRange=";
      const barcodeUrl =
        config.serverBaseUrl +
        "/LabelMakerServlet?labNo=" +
        accessionNumber +
        "&type=order&quantity=1&override=true";
      return (
        <TableCell key={cell.id}>
          <div
            style={{ display: "flex", gap: "0.75rem", alignItems: "center" }}
          >
            <a
              href={barcodeUrl}
              title="Print Barcode"
              target="_blank"
              rel="noreferrer"
              style={{ display: "inline-flex", alignItems: "center" }}
              onClick={(e) => {
                e.preventDefault();
                handleAction(patientGuid, barcodeUrl, true, accessionNumber);
              }}
            >
              <img
                src={barcodeIcon}
                alt="Print Barcode"
                style={{ width: "1.1rem", height: "1.1rem" }}
              />
            </a>
            <a
              href={resultUrl}
              title="Results"
              rel="noreferrer"
              style={{ display: "inline-flex", alignItems: "center" }}
              onClick={(e) => {
                e.preventDefault();
                handleAction(patientGuid, resultUrl, false, accessionNumber);
              }}
            >
              <img
                src={resultIcon}
                alt="Results"
                style={{ width: "1.1rem", height: "1.1rem" }}
              />
            </a>
            <a
              href={validationUrl}
              title="Validate"
              rel="noreferrer"
              style={{ display: "inline-flex", alignItems: "center" }}
              onClick={(e) => {
                e.preventDefault();
                handleAction(
                  patientGuid,
                  validationUrl,
                  false,
                  accessionNumber,
                );
              }}
            >
              <img
                src={validateIcon}
                alt="Validate"
                style={{ width: "1.1rem", height: "1.1rem" }}
              />
            </a>
            <a
              href={reportUrl}
              title="Report"
              target="_blank"
              rel="noreferrer"
              style={{
                display: "inline-flex",
                alignItems: "center",
                color: "black",
              }}
              onClick={(e) => {
                e.preventDefault();
                handleAction(patientGuid, reportUrl, true, accessionNumber);
              }}
            >
              <Printer
                size={20}
                style={{ width: "1.1rem", height: "1.1rem" }}
              />
            </a>
          </div>
        </TableCell>
      );
    } else if (cell.info.header === "countOfOrdersEntered" && cell.value) {
      return (
        <TableCell key={cell.id}>
          <Link style={{ color: "blue" }}>{cell.value}</Link>
        </TableCell>
      );
    } else if (cell.info.header === "priority" && cell.value) {
      const priority = String(cell.value).toUpperCase();
      let bgColor = "#8d8d8d";
      let textColor = "#ffffff";
      if (priority === "STAT") {
        bgColor = "#da1e28";
      } else if (priority === "ASAP") {
        bgColor = "#f1c21b";
        textColor = "#161616";
      } else if (priority === "TIMED") {
        bgColor = "#0f62fe";
      } else if (priority === "FUTURE STAT") {
        bgColor = "#8a3ffc";
      } else if (priority === "ROUTINE") {
        bgColor = "#24a148";
      }
      return (
        <TableCell key={cell.id}>
          <div
            style={{
              display: "inline-flex",
              alignItems: "center",
              justifyContent: "center",
              padding: "0.2rem 0.6rem",
              borderRadius: "0.875rem",
              fontSize: "0.75rem",
              fontWeight: 600,
              backgroundColor: bgColor,
              color: textColor,
              letterSpacing: "0.32px",
              textTransform: "uppercase",
            }}
          >
            {cell.value}
          </div>
        </TableCell>
      );
    } else if (cell.info.header === "testCount") {
      return (
        <TableCell key={cell.id}>
          {isCompleted ? (
            <CheckmarkFilled
              size={16}
              style={{ color: "#24a148" }}
              title="Completed"
            />
          ) : (
            cell.value
          )}
        </TableCell>
      );
    } else {
      return <TableCell key={cell.id}>{cell.value}</TableCell>;
    }
  };

  // -- PANEL TOGGLE COMPONENT --
  const PanelToggle = ({
    view,
    setView,
    activeCount,
    backlogCount,
  }: {
    view: PanelView;
    setView: (v: PanelView) => void;
    activeCount: number;
    backlogCount?: number;
  }) => (
    <div className="dashboard-table-toggle" role="group">
      <button
        type="button"
        className={`dashboard-table-toggle-btn${view === "ACTIVE" ? " dashboard-table-toggle-btn--active" : ""}`}
        onClick={() => setView("ACTIVE")}
      >
        Active
        {view === "ACTIVE" && (
          <span className="dashboard-table-toggle-count">{activeCount}</span>
        )}
      </button>
      <button
        type="button"
        className={`dashboard-table-toggle-btn${view === "BACKLOG" ? " dashboard-table-toggle-btn--active" : ""}`}
        onClick={() => setView("BACKLOG")}
      >
        Backlog
        {(backlogCount ?? 0) > 0 && view !== "BACKLOG" ? (
          <span className="dashboard-table-toggle-count--badge dashboard-table-toggle-count">
            {backlogCount}
          </span>
        ) : view === "BACKLOG" ? (
          <span className="dashboard-table-toggle-count">
            {backlogCount ?? 0}
          </span>
        ) : null}
      </button>
    </div>
  );

  // -- RENDER --
  return (
    <>
      {loading && <Loading description="Loading Dashboard..." />}
      {notificationVisible === true && <AlertDialog />}

      <ComposedModal
        open={paywallBlockedOpen}
        onClose={() => setPaywallBlockedOpen(false)}
      >
        <ModalHeader title="Payment Required" />
        <ModalBody>
          <p>
            This patient has an outstanding balance. Please settle payment
            before collecting the sample.
          </p>
        </ModalBody>
        <ModalFooter>
          <Button kind="primary" onClick={() => setPaywallBlockedOpen(false)}>
            OK
          </Button>
        </ModalFooter>
      </ComposedModal>

      {selectedTile == null ? (
        <div className="home-dashboard-container">
          {tileList.map((tile, index) => (
            <ClickableTile
              key={index}
              className="dashboard-tile"
              title={
                usesInProgressView(tile.type)
                  ? intl.formatMessage({ id: "dashboard.in.progress.tooltip" })
                  : undefined
              }
              onClick={() => handleMaximizeClick(tile)}
            >
              <h3 className="tile-title">{tile.title}</h3>
              <p className="tile-subtitle">{tile.subTitle}</p>
              <p className="tile-value">{tile.value}</p>
              <div className="tile-icon">
                <div
                  onClick={() => handleMaximizeClick(tile)}
                  className="icon-wrapper"
                >
                  <Maximize
                    id="maximizeIcon"
                    size={20}
                    className="clickable-icon"
                  />
                </div>
              </div>
            </ClickableTile>
          ))}
        </div>
      ) : selectedTile.type === "AVERAGE_TURN_AROUND_TIME" ? (
        <div className="dashboard-view">
          <Tile className="dashboard-tile">
            <Grid>
              <Column lg={16} md={8} sm={4}>
                <h3 className="tile-title-view">{selectedTile.title}</h3>
                <div className="tile-icon">
                  <div onClick={handleMinimizeClick} className="icon-wrapper">
                    <Minimize size={20} className="clickable-icon" />
                  </div>
                </div>
              </Column>
            </Grid>
            <div className="home-dashboard-container">
              {averageTimeTileList.map((tile, i) => (
                <Tile key={i} className="dashboard-tile">
                  <h3 className="tile-title">{tile.title}</h3>
                  <p className="tile-value">{tile.value}</p>
                </Tile>
              ))}
            </div>
          </Tile>
        </div>
      ) : isSplitLayout(selectedTile.type) ? (
        /*  SPLIT-PANEL LAYOUT  */
        <div className="dashboard-page-shell">
          <div className="split-dashboard-header">
            <div className="split-dashboard-header__left">
              <div className="split-dashboard-title-group">
                <h2 className="split-dashboard-title">
                  <FormattedMessage id="dashboard.title" />
                </h2>
                <p className="split-dashboard-subtitle">
                  <FormattedMessage id="dashboard.subtitle" />
                </p>
              </div>
            </div>
            <div className="split-summary-strip">
              {summaryCards.map((c) => (
                <div key={c.label} className="split-summary-pill">
                  <span
                    className="split-summary-dot"
                    style={{ background: c.color }}
                  />
                  <span className="split-summary-label">{c.label}</span>
                  <strong className="split-summary-value">{c.value}</strong>
                </div>
              ))}
            </div>
          </div>

          <div className="tabbed-dashboard-body">
            <div className="split-dashboard-tabs-row">
              <div className="split-dashboard-tabs-group">
                <h3 className="split-dashboard-tabs-heading">
                  Samples To Collect
                </h3>
                <div className="dashboard-table-toggle" role="group">
                  <button
                    type="button"
                    className={`dashboard-table-toggle-btn${dashboardTab === "LEFT" && leftPanelView === "ACTIVE" ? " dashboard-table-toggle-btn--active" : ""}`}
                    onClick={() => {
                      setDashboardTab("LEFT");
                      setLeftPanelView("ACTIVE");
                    }}
                  >
                    Today
                  </button>
                  <button
                    type="button"
                    className={`dashboard-table-toggle-btn${dashboardTab === "LEFT" && leftPanelView === "BACKLOG" ? " dashboard-table-toggle-btn--active" : ""}`}
                    onClick={() => {
                      setDashboardTab("LEFT");
                      setLeftPanelView("BACKLOG");
                    }}
                  >
                    Backlog
                  </button>
                </div>
              </div>
              <div className="split-dashboard-tabs-group">
                <h3 className="split-dashboard-tabs-heading">
                  Samples Collected
                </h3>
                <div className="dashboard-table-toggle" role="group">
                  <button
                    type="button"
                    className={`dashboard-table-toggle-btn${dashboardTab === "RIGHT" && rightPanelView === "ACTIVE" ? " dashboard-table-toggle-btn--active" : ""}`}
                    onClick={() => {
                      setDashboardTab("RIGHT");
                      setRightPanelView("ACTIVE");
                    }}
                  >
                    Today
                  </button>
                  <button
                    type="button"
                    className={`dashboard-table-toggle-btn${dashboardTab === "RIGHT" && rightPanelView === "BACKLOG" ? " dashboard-table-toggle-btn--active" : ""}`}
                    onClick={() => {
                      setDashboardTab("RIGHT");
                      setRightPanelView("BACKLOG");
                    }}
                  >
                    Backlog
                  </button>
                </div>
              </div>
            </div>

            <div className="tab-panel-content">
              {/* LEFT PANEL - Tests / Incoming Orders */}
              {dashboardTab === "LEFT" && (
                <div className="split-panel split-panel--left">
                  <div className="split-panel-inner">
                    <div className="split-panel-search">
                      <TextInput
                        id="left-panel-search"
                        labelText=""
                        placeholder={
                          leftPanelView === "ACTIVE"
                            ? intl.formatMessage({
                                id: "dashboard.incoming.search.placeholder",
                              })
                            : intl.formatMessage({
                                id: "dashboard.incoming.search.backlogPlaceholder",
                              })
                        }
                        value={leftSearch}
                        onChange={(e) => setLeftSearch(e.target.value)}
                      />
                    </div>
                    <div className="split-panel-table-wrap">
                      {leftPanelView === "ACTIVE" ? (
                        <>
                          <DataTable
                            rows={incomingOrdersData}
                            headers={incomingOrderHeaders}
                            isSortable
                          >
                            {({
                              rows,
                              headers,
                              getHeaderProps,
                              getTableProps,
                            }) => (
                              <TableContainer title="" description="">
                                <Table {...getTableProps()}>
                                  <TableHead>
                                    <TableRow>
                                      {headers.map((h) => (
                                        <TableHeader
                                          key={h.key}
                                          {...getHeaderProps({ header: h })}
                                        >
                                          {h.header}
                                        </TableHeader>
                                      ))}
                                    </TableRow>
                                  </TableHead>
                                  <TableBody>
                                    {rows.length === 0 ? (
                                      <TableRow>
                                        <TableCell
                                          colSpan={incomingOrderHeaders.length}
                                        >
                                          <p className="split-empty-msg">
                                            No samples awaiting collection.
                                          </p>
                                        </TableCell>
                                      </TableRow>
                                    ) : (
                                      rows.map((row) => (
                                        <TableRow key={row.id}>
                                          {headers.map((h) => {
                                            const cell = row.cells.find(
                                              (c) => c.info.header === h.key,
                                            );
                                            if (h.key === "actions") {
                                              // row.id IS the externalOrderNumber
                                              const isChecking =
                                                paywallCheckingId === row.id;
                                              return (
                                                <TableCell
                                                  key={`${row.id}-actions`}
                                                >
                                                  <button
                                                    disabled={
                                                      !!paywallCheckingId
                                                    }
                                                    onClick={() =>
                                                      handleCollect(row.id)
                                                    }
                                                    style={{
                                                      display: "inline-flex",
                                                      alignItems: "center",
                                                      gap: "0.35rem",
                                                      padding:
                                                        "0.35rem 0.85rem",
                                                      borderRadius: "1rem",
                                                      background:
                                                        paywallCheckingId
                                                          ? "#8d8d8d"
                                                          : "#0f62fe",
                                                      color: "#fff",
                                                      fontSize: "0.78rem",
                                                      fontWeight: 600,
                                                      border: "none",
                                                      cursor: paywallCheckingId
                                                        ? "not-allowed"
                                                        : "pointer",
                                                      letterSpacing: "0.3px",
                                                      whiteSpace: "nowrap",
                                                    }}
                                                  >
                                                    {isChecking
                                                      ? "..."
                                                      : "Collect"}
                                                  </button>
                                                </TableCell>
                                              );
                                            }
                                            const cellVal = cell?.value ?? "-";
                                            const displayVal =
                                              h.key === "patientName" &&
                                              typeof cellVal === "string" &&
                                              cellVal.includes(",")
                                                ? cellVal
                                                    .split(",")
                                                    .map((s: string) =>
                                                      s.trim(),
                                                    )
                                                    .filter(Boolean)
                                                    .reverse()
                                                    .join(" ")
                                                : cellVal;
                                            return (
                                              <TableCell
                                                key={
                                                  cell?.id ||
                                                  `${row.id}-${h.key}`
                                                }
                                              >
                                                {displayVal}
                                              </TableCell>
                                            );
                                          })}
                                        </TableRow>
                                      ))
                                    )}
                                  </TableBody>
                                </Table>
                              </TableContainer>
                            )}
                          </DataTable>
                          <Pagination
                            onChange={({ page: p, pageSize: ps }) => {
                              setLeftQuery((prev) => ({
                                ...prev,
                                page: p,
                                pageSize: ps,
                              }));
                            }}
                            page={leftPage}
                            pageSize={leftPageSize}
                            pageSizes={[10, 20, 50, 100]}
                            totalItems={leftTotalCount}
                            forwardText={intl.formatMessage({
                              id: "pagination.forward",
                            })}
                            backwardText={intl.formatMessage({
                              id: "pagination.backward",
                            })}
                            itemRangeText={(min, max, total) =>
                              intl.formatMessage(
                                { id: "pagination.item-range" },
                                { min, max, total },
                              )
                            }
                            itemsPerPageText={intl.formatMessage({
                              id: "pagination.items-per-page",
                            })}
                            itemText={(min, max) =>
                              intl.formatMessage(
                                { id: "pagination.item" },
                                { min, max },
                              )
                            }
                            pageNumberText={intl.formatMessage({
                              id: "pagination.page-number",
                            })}
                            pageRangeText={(_c, total) =>
                              intl.formatMessage(
                                { id: "pagination.page-range" },
                                { total },
                              )
                            }
                            pageText={(p, unk) =>
                              intl.formatMessage(
                                { id: "pagination.page" },
                                { page: unk ? "" : p },
                              )
                            }
                          />
                        </>
                      ) : (
                        <>
                          <DataTable
                            rows={incomingOrdersData}
                            headers={incomingOrderHeaders}
                            isSortable
                          >
                            {({
                              rows,
                              headers,
                              getHeaderProps,
                              getTableProps,
                            }) => (
                              <TableContainer
                                title=""
                                description="Incoming orders received before today"
                              >
                                <Table {...getTableProps()}>
                                  <TableHead>
                                    <TableRow>
                                      {headers.map((h) => (
                                        <TableHeader
                                          key={h.key}
                                          {...getHeaderProps({ header: h })}
                                        >
                                          {h.header}
                                        </TableHeader>
                                      ))}
                                    </TableRow>
                                  </TableHead>
                                  <TableBody>
                                    {rows.length === 0 ? (
                                      <TableRow>
                                        <TableCell
                                          colSpan={incomingOrderHeaders.length}
                                        >
                                          <p className="split-empty-msg">
                                            No orders in backlog.
                                          </p>
                                        </TableCell>
                                      </TableRow>
                                    ) : (
                                      rows.map((row) => (
                                        <TableRow key={row.id}>
                                          {headers.map((h) => {
                                            if (h.key === "actions") {
                                              const isChecking =
                                                paywallCheckingId === row.id;
                                              return (
                                                <TableCell
                                                  key={`${row.id}-actions`}
                                                >
                                                  <button
                                                    disabled={
                                                      !!paywallCheckingId
                                                    }
                                                    onClick={() =>
                                                      handleCollect(row.id)
                                                    }
                                                    style={{
                                                      display: "inline-flex",
                                                      alignItems: "center",
                                                      gap: "0.35rem",
                                                      padding:
                                                        "0.35rem 0.85rem",
                                                      borderRadius: "1rem",
                                                      background:
                                                        paywallCheckingId
                                                          ? "#8d8d8d"
                                                          : "#0f62fe",
                                                      color: "#fff",
                                                      fontSize: "0.78rem",
                                                      fontWeight: 600,
                                                      border: "none",
                                                      cursor: paywallCheckingId
                                                        ? "not-allowed"
                                                        : "pointer",
                                                      letterSpacing: "0.3px",
                                                      whiteSpace: "nowrap",
                                                    }}
                                                  >
                                                    {isChecking
                                                      ? "..."
                                                      : "Collect"}
                                                  </button>
                                                </TableCell>
                                              );
                                            }
                                            const cell = row.cells.find(
                                              (c) => c.info.header === h.key,
                                            );
                                            const cellVal = cell?.value ?? "-";
                                            const displayVal =
                                              h.key === "patientName" &&
                                              typeof cellVal === "string" &&
                                              cellVal.includes(",")
                                                ? cellVal
                                                    .split(",")
                                                    .map((s: string) =>
                                                      s.trim(),
                                                    )
                                                    .filter(Boolean)
                                                    .reverse()
                                                    .join(" ")
                                                : cellVal;
                                            return (
                                              <TableCell
                                                key={
                                                  cell?.id ||
                                                  `${row.id}-${h.key}`
                                                }
                                              >
                                                {displayVal}
                                              </TableCell>
                                            );
                                          })}
                                        </TableRow>
                                      ))
                                    )}
                                  </TableBody>
                                </Table>
                              </TableContainer>
                            )}
                          </DataTable>
                          <Pagination
                            onChange={({ page: p, pageSize: ps }) => {
                              setLeftQuery((prev) => ({
                                ...prev,
                                page: p,
                                pageSize: ps,
                              }));
                            }}
                            page={leftPage}
                            pageSize={leftPageSize}
                            pageSizes={[10, 20, 50, 100]}
                            totalItems={leftTotalCount}
                            forwardText={intl.formatMessage({
                              id: "pagination.forward",
                            })}
                            backwardText={intl.formatMessage({
                              id: "pagination.backward",
                            })}
                            itemRangeText={(min, max, total) =>
                              intl.formatMessage(
                                { id: "pagination.item-range" },
                                { min, max, total },
                              )
                            }
                            itemsPerPageText={intl.formatMessage({
                              id: "pagination.items-per-page",
                            })}
                            itemText={(min, max) =>
                              intl.formatMessage(
                                { id: "pagination.item" },
                                { min, max },
                              )
                            }
                            pageNumberText={intl.formatMessage({
                              id: "pagination.page-number",
                            })}
                            pageRangeText={(_c, total) =>
                              intl.formatMessage(
                                { id: "pagination.page-range" },
                                { total },
                              )
                            }
                            pageText={(p, unk) =>
                              intl.formatMessage(
                                { id: "pagination.page" },
                                { page: unk ? "" : p },
                              )
                            }
                          />
                        </>
                      )}
                    </div>
                  </div>
                </div>
              )}

              {/* RIGHT PANEL - Active Orders / Backlog */}
              {dashboardTab === "RIGHT" && (
                <div className="split-panel split-panel--right">
                  <div className="split-panel-inner">
                    {rightPanelView === "ACTIVE" &&
                      tilesWithTabs.includes(selectedTile.type) && (
                        <div style={{ marginBottom: "0.75rem" }}>
                          <Tabs>
                            {hasRole(userSessionDetails, Roles.GLOBAL_ADMIN) ? (
                              <TabList
                                style={{ width: "100%" }}
                                aria-label="Department tabs"
                                contained
                              >
                                <Tab
                                  onClick={() => setSelectedTestSection("all")}
                                >
                                  <FormattedMessage id="all.label" />
                                </Tab>
                                {testSections?.map((item, id) => (
                                  <Tab
                                    key={id}
                                    onClick={() =>
                                      setSelectedTestSection(item.id)
                                    }
                                  >
                                    {item.value}
                                  </Tab>
                                ))}
                              </TabList>
                            ) : (
                              <TabList
                                style={{ width: "100%" }}
                                aria-label="Department tabs"
                                contained
                              >
                                {testSections?.map((item, id) => (
                                  <Tab
                                    key={id}
                                    onClick={() =>
                                      setSelectedTestSection(item.id)
                                    }
                                  >
                                    {item.value}
                                  </Tab>
                                ))}
                              </TabList>
                            )}
                          </Tabs>
                        </div>
                      )}

                    {pagination && rightPanelView === "ACTIVE" && (
                      <div
                        style={{
                          display: "flex",
                          justifyContent: "flex-end",
                          alignItems: "center",
                          gap: "0.5rem",
                          marginBottom: "0.5rem",
                        }}
                      >
                        <Link>
                          {currentApiPage} / {totalApiPages}
                        </Link>
                        <Button
                          hasIconOnly
                          onClick={loadPreviousResultsPage}
                          disabled={!previousPage}
                          renderIcon={ArrowLeft}
                          iconDescription="previous"
                          size="sm"
                        />
                        <Button
                          hasIconOnly
                          onClick={loadNextResultsPage}
                          disabled={!nextPage}
                          renderIcon={ArrowRight}
                          iconDescription="next"
                          size="sm"
                        />
                      </div>
                    )}

                    <div className="split-panel-search">
                      <TextInput
                        id="right-panel-search"
                        labelText=""
                        placeholder={
                          rightPanelView === "ACTIVE"
                            ? intl.formatMessage({
                                id: "dashboard.orders.search.placeholder",
                              })
                            : "Search backlog by lab number, patient..."
                        }
                        value={rightSearch}
                        onChange={(e) => setRightSearch(e.target.value)}
                      />
                    </div>

                    <div className="split-panel-table-wrap">
                      {rightPanelView === "ACTIVE" ? (
                        <>
                          <DataTable
                            rows={
                              isSplitLayout(selectedTile?.type)
                                ? data
                                : filteredRightData.slice(
                                    (rightPage - 1) * rightPageSize,
                                    rightPage * rightPageSize,
                                  )
                            }
                            headers={
                              isSplitLayout(selectedTile.type)
                                ? groupedOrderHeaders
                                : selectedTile.type !==
                                    "ORDERS_ENTERED_BY_USER_TODAY"
                                  ? orderHeaders
                                  : userHeaders
                            }
                            isSortable
                          >
                            {({
                              rows,
                              headers,
                              getHeaderProps,
                              getTableProps,
                            }) => (
                              <TableContainer title="" description="">
                                <Table {...getTableProps()}>
                                  <TableHead>
                                    <TableRow>
                                      {headers.map((h) => (
                                        <TableHeader
                                          key={h.key}
                                          {...getHeaderProps({ header: h })}
                                        >
                                          {h.header}
                                        </TableHeader>
                                      ))}
                                    </TableRow>
                                  </TableHead>
                                  <TableBody>
                                    {rows.length === 0 ? (
                                      <TableRow>
                                        <TableCell
                                          colSpan={groupedOrderHeaders.length}
                                        >
                                          <p className="split-empty-msg">
                                            No samples collected today.
                                          </p>
                                        </TableCell>
                                      </TableRow>
                                    ) : (
                                      rows.map((row) => (
                                        <TableRow
                                          key={row.id}
                                          onClick={() => {
                                            if (
                                              selectedTile.type ===
                                              "ORDERS_ENTERED_BY_USER_TODAY"
                                            )
                                              viewUserOrders(row);
                                          }}
                                        >
                                          {headers.map((h) => {
                                            const cell = row.cells.find(
                                              (c) => c.info.header === h.key,
                                            );
                                            return cell ? (
                                              renderCell(cell, row)
                                            ) : (
                                              <TableCell
                                                key={`${row.id}-${h.key}`}
                                              />
                                            );
                                          })}
                                        </TableRow>
                                      ))
                                    )}
                                  </TableBody>
                                </Table>
                              </TableContainer>
                            )}
                          </DataTable>
                          <Pagination
                            onChange={({ page: p, pageSize: ps }) => {
                              setRightQuery((prev) => ({
                                ...prev,
                                page: p,
                                pageSize: ps,
                              }));
                            }}
                            page={rightPage}
                            pageSize={rightPageSize}
                            pageSizes={[10, 20, 50, 100]}
                            totalItems={
                              isSplitLayout(selectedTile?.type)
                                ? rightTotalCount
                                : filteredRightData.length
                            }
                            forwardText={intl.formatMessage({
                              id: "pagination.forward",
                            })}
                            backwardText={intl.formatMessage({
                              id: "pagination.backward",
                            })}
                            itemRangeText={(min, max, total) =>
                              intl.formatMessage(
                                { id: "pagination.item-range" },
                                { min, max, total },
                              )
                            }
                            itemsPerPageText={intl.formatMessage({
                              id: "pagination.items-per-page",
                            })}
                            itemText={(min, max) =>
                              intl.formatMessage(
                                { id: "pagination.item" },
                                { min, max },
                              )
                            }
                            pageNumberText={intl.formatMessage({
                              id: "pagination.page-number",
                            })}
                            pageRangeText={(_c, total) =>
                              intl.formatMessage(
                                { id: "pagination.page-range" },
                                { total },
                              )
                            }
                            pageText={(p, unk) =>
                              intl.formatMessage(
                                { id: "pagination.page" },
                                { page: unk ? "" : p },
                              )
                            }
                          />
                        </>
                      ) : (
                        <>
                          <DataTable
                            rows={
                              isSplitLayout(selectedTile?.type)
                                ? data
                                : filteredBacklogData.slice(
                                    (rightPage - 1) * rightPageSize,
                                    rightPage * rightPageSize,
                                  )
                            }
                            headers={groupedOrderHeaders}
                            isSortable
                          >
                            {({
                              rows,
                              headers,
                              getHeaderProps,
                              getTableProps,
                            }) => (
                              <TableContainer
                                title=""
                                description="Orders moved here after 24 h inactivity"
                              >
                                <Table {...getTableProps()}>
                                  <TableHead>
                                    <TableRow>
                                      {headers.map((h) => (
                                        <TableHeader
                                          key={h.key}
                                          {...getHeaderProps({ header: h })}
                                        >
                                          {h.header}
                                        </TableHeader>
                                      ))}
                                    </TableRow>
                                  </TableHead>
                                  <TableBody>
                                    {rows.length === 0 ? (
                                      <TableRow>
                                        <TableCell
                                          colSpan={groupedOrderHeaders.length}
                                        >
                                          <p className="split-empty-msg">
                                            No orders in backlog.
                                          </p>
                                        </TableCell>
                                      </TableRow>
                                    ) : (
                                      rows.map((row) => (
                                        <TableRow key={row.id}>
                                          {headers.map((h) => {
                                            const cell = row.cells.find(
                                              (c) => c.info.header === h.key,
                                            );
                                            return cell ? (
                                              renderCell(cell, row)
                                            ) : (
                                              <TableCell
                                                key={`${row.id}-${h.key}`}
                                              />
                                            );
                                          })}
                                        </TableRow>
                                      ))
                                    )}
                                  </TableBody>
                                </Table>
                              </TableContainer>
                            )}
                          </DataTable>
                          <Pagination
                            onChange={({ page: p, pageSize: ps }) => {
                              setRightQuery((prev) => ({
                                ...prev,
                                page: p,
                                pageSize: ps,
                              }));
                            }}
                            page={rightPage}
                            pageSize={rightPageSize}
                            pageSizes={[10, 20, 50, 100]}
                            totalItems={
                              isSplitLayout(selectedTile?.type)
                                ? rightTotalCount
                                : filteredBacklogData.length
                            }
                            forwardText={intl.formatMessage({
                              id: "pagination.forward",
                            })}
                            backwardText={intl.formatMessage({
                              id: "pagination.backward",
                            })}
                            itemRangeText={(min, max, total) =>
                              intl.formatMessage(
                                { id: "pagination.item-range" },
                                { min, max, total },
                              )
                            }
                            itemsPerPageText={intl.formatMessage({
                              id: "pagination.items-per-page",
                            })}
                            itemText={(min, max) =>
                              intl.formatMessage(
                                { id: "pagination.item" },
                                { min, max },
                              )
                            }
                            pageNumberText={intl.formatMessage({
                              id: "pagination.page-number",
                            })}
                            pageRangeText={(_c, total) =>
                              intl.formatMessage(
                                { id: "pagination.page-range" },
                                { total },
                              )
                            }
                            pageText={(p, unk) =>
                              intl.formatMessage(
                                { id: "pagination.page" },
                                { page: unk ? "" : p },
                              )
                            }
                          />
                        </>
                      )}
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      ) : (
        /*  STANDARD SINGLE-PANEL DETAIL VIEW  */
        <div className="dashboard-view">
          <Tile className="dashboard-tile">
            <Grid>
              <Column lg={16} md={8} sm={4}>
                <h3 className="tile-title-view">{selectedTile.title}</h3>
                <p className="tile-subtitle-view">{selectedTile.subTitle}</p>
                <p className="tile-value-view">{selectedTile.value}</p>
                <div className="tile-icon">
                  <div onClick={handleMinimizeClick} className="icon-wrapper">
                    <Minimize size={20} className="clickable-icon" />
                  </div>
                </div>
              </Column>
            </Grid>
            <div className="gridBoundary">
              <Grid>
                <Column lg={16} md={8} sm={4}>
                  {pagination && (
                    <Grid>
                      <Column lg={14} />
                      <Column
                        lg={2}
                        style={{
                          display: "flex",
                          flexDirection: "column",
                          alignItems: "center",
                          gap: "10px",
                        }}
                      >
                        <Link>
                          {currentApiPage} / {totalApiPages}
                        </Link>
                        <div style={{ display: "flex", gap: "10px" }}>
                          <Button
                            hasIconOnly
                            onClick={loadPreviousResultsPage}
                            disabled={!previousPage}
                            renderIcon={ArrowLeft}
                            iconDescription="previous"
                          />
                          <Button
                            hasIconOnly
                            onClick={loadNextResultsPage}
                            disabled={!nextPage}
                            renderIcon={ArrowRight}
                            iconDescription="next"
                          />
                        </div>
                      </Column>
                    </Grid>
                  )}
                  {tilesWithTabs.includes(selectedTile.type) && (
                    <Grid>
                      <Column lg={16} md={8} sm={4}>
                        <Tabs>
                          {hasRole(userSessionDetails, Roles.GLOBAL_ADMIN) ? (
                            <TabList
                              style={{ width: "100%" }}
                              aria-label="List of tabs"
                              contained
                            >
                              <Tab
                                onClick={() => setSelectedTestSection("all")}
                              >
                                <FormattedMessage id="all.label" />
                              </Tab>
                              {testSections?.map((item, id) => (
                                <Tab
                                  key={id}
                                  onClick={() =>
                                    setSelectedTestSection(item.id)
                                  }
                                >
                                  {item.value}
                                </Tab>
                              ))}
                            </TabList>
                          ) : (
                            <TabList
                              style={{ width: "100%" }}
                              aria-label="List of tabs"
                              contained
                            >
                              {testSections?.map((item, id) => (
                                <Tab
                                  key={id}
                                  onClick={() =>
                                    setSelectedTestSection(item.id)
                                  }
                                >
                                  {item.value}
                                </Tab>
                              ))}
                            </TabList>
                          )}
                        </Tabs>
                      </Column>
                    </Grid>
                  )}
                  <Grid className="dashboard-table-toolbar">
                    <Column lg={6} md={4} sm={4}>
                      <TextInput
                        id="std-order-search"
                        labelText={intl.formatMessage({
                          id: "dashboard.orders.search.label",
                        })}
                        placeholder={intl.formatMessage({
                          id: "dashboard.orders.search.placeholder",
                        })}
                        value={rightSearch}
                        onChange={(e) => setRightSearch(e.target.value)}
                      />
                    </Column>
                  </Grid>
                  <DataTable
                    rows={filteredRightData.slice(
                      (rightPage - 1) * rightPageSize,
                      rightPage * rightPageSize,
                    )}
                    headers={
                      selectedTile.type === "ORDERS_ENTERED_BY_USER_TODAY"
                        ? userHeaders
                        : isSplitLayout(selectedTile.type)
                          ? groupedOrderHeaders
                          : orderHeaders
                    }
                    isSortable
                  >
                    {({ rows, headers, getHeaderProps, getTableProps }) => (
                      <TableContainer title="" description="">
                        <Table {...getTableProps()}>
                          <TableHead>
                            <TableRow>
                              {headers.map((h) => (
                                <TableHeader
                                  key={h.key}
                                  {...getHeaderProps({ header: h })}
                                >
                                  {h.header}
                                </TableHeader>
                              ))}
                            </TableRow>
                          </TableHead>
                          <TableBody>
                            {rows.map((row) => (
                              <TableRow
                                key={row.id}
                                onClick={() => {
                                  if (
                                    selectedTile.type ===
                                    "ORDERS_ENTERED_BY_USER_TODAY"
                                  )
                                    viewUserOrders(row);
                                }}
                              >
                                {headers.map((h) => {
                                  const cell = row.cells.find(
                                    (c) => c.info.header === h.key,
                                  );
                                  return cell ? (
                                    renderCell(cell, row)
                                  ) : (
                                    <TableCell key={`${row.id}-${h.key}`} />
                                  );
                                })}
                              </TableRow>
                            ))}
                          </TableBody>
                        </Table>
                      </TableContainer>
                    )}
                  </DataTable>
                  <Pagination
                    onChange={({ page: p, pageSize: ps }) => {
                      setRightPage(p);
                      setRightPageSize(ps);
                    }}
                    page={rightPage}
                    pageSize={rightPageSize}
                    pageSizes={[10, 20, 30, 50, 100]}
                    totalItems={filteredRightData.length}
                    forwardText={intl.formatMessage({
                      id: "pagination.forward",
                    })}
                    backwardText={intl.formatMessage({
                      id: "pagination.backward",
                    })}
                    itemRangeText={(min, max, total) =>
                      intl.formatMessage(
                        { id: "pagination.item-range" },
                        { min, max, total },
                      )
                    }
                    itemsPerPageText={intl.formatMessage({
                      id: "pagination.items-per-page",
                    })}
                    itemText={(min, max) =>
                      intl.formatMessage(
                        { id: "pagination.item" },
                        { min, max },
                      )
                    }
                    pageNumberText={intl.formatMessage({
                      id: "pagination.page-number",
                    })}
                    pageRangeText={(_c, total) =>
                      intl.formatMessage(
                        { id: "pagination.page-range" },
                        { total },
                      )
                    }
                    pageText={(p, unk) =>
                      intl.formatMessage(
                        { id: "pagination.page" },
                        { page: unk ? "" : p },
                      )
                    }
                  />
                </Column>
              </Grid>
            </div>
          </Tile>
        </div>
      )}
    </>
  );
};

export default HomeDashBoard;
