import React, { useState, useEffect, useRef, useCallback } from "react";
import { Button, Search, Loading, Tag, Theme } from "@carbon/react";
import { FormattedMessage, useIntl } from "react-intl";
import SearchOutput from "./searchOutput";
import { fetchPatientData, useAutocomplete } from "./searchService";
import "./searchBar.css";

const SearchBar = ({ id = "searchItem", autoFocus = false }) => {
  const [searchInput, setSearchInput] = useState("");
  const [loading, setLoading] = useState(false);
  const [patientData, setPatientData] = useState([]);
  const [hasMore, setHasMore] = useState(false);
  const intl = useIntl();
  const debounceTimerRef = useRef(null);
  const abortControllerRef = useRef(null);
  const searchSeqRef = useRef(0);

  const {
    textValue,
    onChange: handleAutocompleteChange,
    onKeyDown: handleAutocompleteKeyDown,
    setTextValue,
  } = useAutocomplete({
    value: searchInput,
    suggestions: [],
    allowFreeText: true,
    onDelete: (patientId) => {
      setPatientData((prevData) =>
        prevData.filter((patient) => patient.patientID !== patientId),
      );
    },
  });

  useEffect(() => {
    if (autoFocus) {
      document.getElementById(id)?.focus();
    }
  }, [autoFocus, id]);

  useEffect(() => {
    return () => {
      if (debounceTimerRef.current) {
        clearTimeout(debounceTimerRef.current);
      }
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
      }
    };
  }, []);

  const cancelInFlight = useCallback(() => {
    if (debounceTimerRef.current) {
      clearTimeout(debounceTimerRef.current);
      debounceTimerRef.current = null;
    }
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
      abortControllerRef.current = null;
    }
  }, []);

  const runSearch = useCallback(
    (rawQuery) => {
      cancelInFlight();
      const trimmed = String(rawQuery ?? "").trim();
      const seq = ++searchSeqRef.current;

      if (trimmed.length < 2) {
        setPatientData([]);
        setHasMore(false);
        setLoading(false);
        return;
      }

      const controller = new AbortController();
      abortControllerRef.current = controller;
      setLoading(true);

      fetchPatientData(
        trimmed,
        (result) => {
          if (controller.signal.aborted || seq !== searchSeqRef.current) {
            return;
          }
          const items = Array.isArray(result?.items)
            ? result.items.filter((item) => item && item.patientID)
            : [];
          setPatientData(items);
          setHasMore(Boolean(result?.hasMore));
          setLoading(false);
        },
        controller.signal,
      );
    },
    [cancelInFlight],
  );

  const handleClearSearch = () => {
    cancelInFlight();
    searchSeqRef.current += 1;
    setSearchInput("");
    setTextValue("");
    setPatientData([]);
    setHasMore(false);
    setLoading(false);
  };

  const handleSearch = () => {
    runSearch(searchInput);
  };

  const handleChange = (e) => {
    const userInput = e?.target?.value || "";
    setSearchInput(userInput);
    handleAutocompleteChange(e);

    if (debounceTimerRef.current) {
      clearTimeout(debounceTimerRef.current);
    }

    const trimmed = userInput.trim();
    if (trimmed.length < 2) {
      cancelInFlight();
      searchSeqRef.current += 1;
      setPatientData([]);
      setHasMore(false);
      setLoading(false);
      return;
    }

    debounceTimerRef.current = setTimeout(() => {
      runSearch(userInput);
    }, 300);
  };

  return (
    <div className="search-bar-main">
      <div className="search-bar-container">
        {/* Theme wrapper ONLY around Search input to make it light */}
        <Theme theme="white">
          <Search
            size="sm"
            placeholder={intl.formatMessage({ id: "label.button.search" })}
            labelText={intl.formatMessage({ id: "label.button.search" })}
            closeButtonLabelText={intl.formatMessage({
              id: "label.button.clear",
            })}
            id={id}
            value={textValue}
            onChange={handleChange}
            onKeyDown={handleAutocompleteKeyDown}
            onClear={handleClearSearch}
            className="search-input"
            autoComplete="on"
          />
        </Theme>
        <Button
          id={`${id}-btn`}
          size="sm"
          style={{ width: 50 }}
          onClick={handleSearch}
          aria-label={intl.formatMessage({ id: "label.button.search" })}
        >
          <FormattedMessage id="label.button.search" />
        </Button>
        {/* Dropdown results — inside .search-bar-container so position:absolute top:100% anchors correctly */}
        {(loading || patientData.length > 0) && (
          <div className="patients">
            {loading ? (
              <Loading
                description={intl.formatMessage({ id: "label.loading" })}
                withOverlay={false}
              />
            ) : (
              <>
                <div>
                  <em
                    style={{
                      fontFamily: "serif",
                      color: "#000",
                      marginLeft: "10px",
                    }}
                  >
                    <FormattedMessage id="sidenav.label.results" />:
                  </em>{" "}
                  <Tag size="sm" type="blue">
                    {patientData.length}
                  </Tag>
                </div>
                <SearchOutput
                  loading={loading}
                  patientData={patientData}
                  hasMore={hasMore}
                />
              </>
            )}
          </div>
        )}
      </div>
    </div>
  );
};

export default SearchBar;
