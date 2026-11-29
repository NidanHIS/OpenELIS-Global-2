import React from "react";
import { PaginationNav, Select, SelectItem } from "@carbon/react";
import { useIntl } from "react-intl";

interface DashboardPagerProps {
  id: string;
  /** 1-based current page */
  page: number;
  pageSize: number;
  pageSizes: number[];
  totalItems: number;
  onChange: (next: { page: number; pageSize: number }) => void;
}

/**
 * Dashboard table pager: items-per-page choice, "1-10 of N items", and a
 * numbered jump bar (1 2 3 ... N) where any page can be reached directly.
 *
 * Carbon's <Pagination> renders one <option> per page in its page dropdown,
 * which grows without bound; <PaginationNav> shows a fixed number of page
 * buttons and puts the remaining pages behind "..." selectors.
 */
const DashboardPager: React.FC<DashboardPagerProps> = ({
  id,
  page,
  pageSize,
  pageSizes,
  totalItems,
  onChange,
}) => {
  const intl = useIntl();
  const totalPages = Math.max(1, Math.ceil(totalItems / pageSize));
  const first = totalItems === 0 ? 0 : (page - 1) * pageSize + 1;
  const last = Math.min(page * pageSize, totalItems);

  const navLabels: Record<string, string> = {
    "carbon.pagination-nav.next": intl.formatMessage({
      id: "pagination.forward",
    }),
    "carbon.pagination-nav.previous": intl.formatMessage({
      id: "pagination.backward",
    }),
    "carbon.pagination-nav.item": intl.formatMessage({
      id: "pagination.nav.page",
    }),
    "carbon.pagination-nav.active": intl.formatMessage({
      id: "pagination.nav.active",
    }),
    "carbon.pagination-nav.of": intl.formatMessage({
      id: "pagination.nav.of",
    }),
  };

  return (
    <div className="dashboard-pager" data-testid={`${id}-pager`}>
      <div className="dashboard-pager__size">
        <Select
          id={`${id}-page-size`}
          inline
          size="sm"
          labelText={intl.formatMessage({ id: "pagination.items-per-page" })}
          value={pageSize}
          onChange={(e: React.ChangeEvent<HTMLSelectElement>) =>
            onChange({ page: 1, pageSize: Number(e.target.value) })
          }
        >
          {pageSizes.map((size) => (
            <SelectItem key={size} value={size} text={String(size)} />
          ))}
        </Select>
        <span className="dashboard-pager__range">
          {intl.formatMessage(
            { id: "pagination.item-range" },
            { min: first, max: last, total: totalItems },
          )}
        </span>
      </div>
      <PaginationNav
        className="dashboard-pager__nav"
        totalItems={totalPages}
        page={Math.min(page, totalPages) - 1}
        itemsShown={7}
        onChange={(index: number) => onChange({ page: index + 1, pageSize })}
        translateWithId={(messageId: string) =>
          navLabels[messageId] ?? messageId
        }
      />
    </div>
  );
};

export default DashboardPager;
