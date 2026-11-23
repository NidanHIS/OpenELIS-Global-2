package org.openelisglobal.common.rest.provider;

import ca.uhn.fhir.rest.client.api.IGenericClient;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.InvocationTargetException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.validator.GenericValidator;
import org.hl7.fhir.r4.model.Coding;
import org.hl7.fhir.r4.model.ServiceRequest;
import org.openelisglobal.analysis.service.AnalysisService;
import org.openelisglobal.analysis.valueholder.Analysis;
import org.openelisglobal.common.rest.provider.bean.homedashboard.AverageTimeDisplayBean;
import org.openelisglobal.common.rest.provider.bean.homedashboard.DashBoardMetrics;
import org.openelisglobal.common.rest.provider.bean.homedashboard.DashBoardTile;
import org.openelisglobal.common.rest.provider.bean.homedashboard.OrderDisplayBean;
import org.openelisglobal.common.rest.provider.form.PatientDashBoardForm;
import org.openelisglobal.common.rest.util.PatientDashBoardPaging;
import org.openelisglobal.common.services.IStatusService;
import org.openelisglobal.common.services.StatusService.AnalysisStatus;
import org.openelisglobal.common.services.StatusService.ExternalOrderStatus;
import org.openelisglobal.common.util.DateUtil;
import org.openelisglobal.dataexchange.fhir.FhirConfig;
import org.openelisglobal.dataexchange.fhir.FhirUtil;
import org.openelisglobal.dataexchange.order.valueholder.ElectronicOrder;
import org.openelisglobal.dataexchange.service.order.ElectronicOrderService;
import org.openelisglobal.patient.service.PatientService;
import org.openelisglobal.patient.valueholder.Patient;
import org.openelisglobal.sample.service.SampleService;
import org.openelisglobal.sample.valueholder.Sample;
import org.openelisglobal.samplehuman.service.SampleHumanService;
import org.openelisglobal.systemuser.service.SystemUserService;
import org.openelisglobal.systemuser.valueholder.SystemUser;
import org.openelisglobal.test.service.TestService;
import org.openelisglobal.test.valueholder.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping(value = "/rest/")
public class PatientDashBoardProvider {

    @Autowired
    AnalysisService analysisService;

    @Autowired
    IStatusService iStatusService;

    @Autowired
    ElectronicOrderService electronicOrderService;

    @Autowired
    SampleHumanService sampleHumanService;

    @Autowired
    private SampleService sampleService;

    @Autowired
    private FhirUtil fhirUtil;

    @Autowired
    private FhirConfig fhirConfig;

    @Autowired
    private TestService testService;

    @Autowired
    SystemUserService systemUserService;

    @Autowired
    private PatientService patientService;

    private double calculateAverageReceptionToValidationTime() {
        List<Analysis> analyses = analysisService.getAnalysesCompletedOnByStatusId(DateUtil.getNowAsSqlDate(),
                iStatusService.getStatusID(AnalysisStatus.Finalized));
        return calculateAverageReceptionToValidationTime(analyses);
    }

    private double calculateAverageReceptionToValidationTime(List<Analysis> analyses) {
        if (analyses == null || analyses.isEmpty()) {
            return 0.0;
        }
        List<Long> hours = new ArrayList<>();
        analyses.forEach(analysis -> {
            if (analysis == null || analysis.getStartedDate() == null || analysis.getReleasedDate() == null) {
                return;
            }
            LocalDate localStartDate = analysis.getStartedDate().toLocalDate();
            LocalDate localEndDate = analysis.getReleasedDate().toLocalDate();
            Long hoursDiff = Duration.between(localStartDate.atStartOfDay(), localEndDate.atStartOfDay()).toHours();
            hours.add(hoursDiff);
        });

        long sum = 0;
        if (!hours.isEmpty()) {
            for (Long h : hours) {
                sum += h;
            }
        }
        return hours.isEmpty() ? 0.0 : (double) sum / hours.size();
    }

    private double calculateAverageReceptionToResultTime() {
        Set<Integer> statusIdSet = new HashSet<>();
        statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
        List<Analysis> analyses = analysisService
                .getAnalysesResultEnteredOnExcludedByStatusId(DateUtil.getNowAsSqlDate(), statusIdSet);

        if (analyses == null || analyses.isEmpty()) {
            return 0.0;
        }
        List<Long> hours = new ArrayList<>();
        analyses.forEach(analysis -> {
            if (analysis == null || analysis.getStartedDate() == null || analysis.getCompletedDate() == null) {
                return;
            }
            LocalDate localStartDate = analysis.getStartedDate().toLocalDate();
            LocalDate localEndDate = analysis.getCompletedDate().toLocalDate();
            Long hoursDiff = Duration.between(localStartDate.atStartOfDay(), localEndDate.atStartOfDay()).toHours();
            hours.add(hoursDiff);
        });

        long sum = 0;
        if (!hours.isEmpty()) {
            for (Long h : hours) {
                sum += h;
            }
        }
        return hours.isEmpty() ? 0.0 : (double) sum / hours.size();
    }

    private double calculateAverageResultToValidationTime() {
        List<Analysis> analyses = analysisService.getAnalysesCompletedOnByStatusId(DateUtil.getNowAsSqlDate(),
                iStatusService.getStatusID(AnalysisStatus.Finalized));

        if (analyses == null || analyses.isEmpty()) {
            return 0.0;
        }
        List<Long> hours = new ArrayList<>();
        analyses.forEach(analysis -> {
            if (analysis == null || analysis.getCompletedDate() == null || analysis.getReleasedDate() == null) {
                return;
            }
            LocalDate localStartDate = analysis.getCompletedDate().toLocalDate();
            LocalDate localEndDate = analysis.getReleasedDate().toLocalDate();
            Long hoursDiff = Duration.between(localStartDate.atStartOfDay(), localEndDate.atStartOfDay()).toHours();
            hours.add(hoursDiff);
        });

        long sum = 0;
        if (!hours.isEmpty()) {
            for (Long h : hours) {
                sum += h;
            }
        }
        return hours.isEmpty() ? 0.0 : (double) sum / hours.size();
    }

    private List<Analysis> analysesWithDelayedTurnAroundTime() {
        List<Analysis> analyses = analysisService.getAnalysesCompletedOnByStatusId(DateUtil.getNowAsSqlDate(),
                iStatusService.getStatusID(AnalysisStatus.Finalized));
        return analysesWithDelayedTurnAroundTime(analyses);
    }

    private List<Analysis> analysesWithDelayedTurnAroundTime(List<Analysis> analyses) {
        List<Analysis> delayedAnalyses = new ArrayList<>();
        if (analyses == null || analyses.isEmpty()) {
            return delayedAnalyses;
        }
        analyses.forEach(analysis -> {
            if (analysis == null || analysis.getStartedDate() == null || analysis.getReleasedDate() == null) {
                return;
            }
            LocalDate localStartDate = analysis.getStartedDate().toLocalDate();
            LocalDate localEndDate = analysis.getReleasedDate().toLocalDate();
            Long hoursDiff = Duration.between(localStartDate.atStartOfDay(), localEndDate.atStartOfDay()).toHours();
            if (hoursDiff > 96) {
                delayedAnalyses.add(analysis);
            }
        });
        return delayedAnalyses;
    }

    private List<Analysis> unprintedResults() {
        List<Analysis> analyses = analysisService.getAnalysesCompletedOnByStatusId(DateUtil.getNowAsSqlDate(),
                iStatusService.getStatusID(AnalysisStatus.Finalized));
        return unprintedResults(analyses);
    }

    private List<Analysis> unprintedResults(List<Analysis> analyses) {
        List<Analysis> unprintedAnalyses = new ArrayList<>();
        if (analyses == null) {
            return unprintedAnalyses;
        }
        analyses.forEach(a -> {
            if (a != null && !analysisService.patientReportHasBeenDone(a)) {
                unprintedAnalyses.add(a);
            }
        });
        return unprintedAnalyses;
    }

    private List<OrderDisplayBean> convertAnalysesToOrderBean(List<Analysis> analyses) {
        List<OrderDisplayBean> orderBeanList = new ArrayList<>();
        if (analyses != null) {
            analyses.forEach(analysis -> {
                if (analysis != null) {
                    OrderDisplayBean orderBean = new OrderDisplayBean();
                    orderBean.setId(analysis.getId());
                    Sample sample = analysis.getSampleItem() != null ? analysis.getSampleItem().getSample() : null;
                    if (sample != null) {
                        Patient patient = sampleHumanService.getPatientForSample(sample);
                        orderBean.setPriority(sample.getPriority() != null ? sample.getPriority().toString() : "");
                        orderBean.setLabNumber(sample.getAccessionNumber() != null ? sample.getAccessionNumber() : "");
                        orderBean.setPatientId(getPatientDisplayId(patient));
                        orderBean.setPatientName(getPatientName(patient));
                        orderBean.setPatientGuid(
                                patient != null ? StringUtils.defaultString(patientService.getGUID(patient)) : "");
                    }
                    orderBean.setOrderDate(analysis.getStartedDateForDisplay());
                    orderBean.setTestName(analysis.getTest() != null ? analysis.getTest().getLocalizedName() : "");
                    orderBean
                            .setTestSection(analysis.getTestSection() != null ? analysis.getTestSection().getId() : "");
                    orderBeanList.add(orderBean);
                }
            });
        }

        return orderBeanList;
    }

    private List<OrderDisplayBean> convertAnalysesToGroupedOrderBean(List<Analysis> pendingResultAnalyses,
            List<Analysis> pendingValidationAnalyses) {
        Map<String, OrderDisplayBean> groupedOrders = new LinkedHashMap<>();

        addAnalysesToGroupedOrders(groupedOrders, pendingResultAnalyses, true);
        addAnalysesToGroupedOrders(groupedOrders, pendingValidationAnalyses, false);

        groupedOrders.values().forEach(orderBean -> orderBean
                .setTestCount(orderBean.getPendingResultCount() + orderBean.getPendingValidationCount()));

        return new ArrayList<>(groupedOrders.values());
    }

    private void addAnalysesToGroupedOrders(Map<String, OrderDisplayBean> groupedOrders, List<Analysis> analyses,
            boolean pendingResult) {
        if (analyses == null) {
            return;
        }

        analyses.forEach(analysis -> {
            if (analysis == null) {
                return;
            }

            Sample sample = analysis.getSampleItem() != null ? analysis.getSampleItem().getSample() : null;
            String labNumber = sample != null ? sample.getAccessionNumber() : null;
            String key = labNumber != null ? labNumber : analysis.getId();

            OrderDisplayBean orderBean = groupedOrders.computeIfAbsent(key, ignoredKey -> {
                OrderDisplayBean bean = new OrderDisplayBean();
                bean.setId(analysis.getId());

                if (sample != null) {
                    Patient patient = sampleHumanService.getPatientForSample(sample);
                    bean.setPriority(sample.getPriority() != null ? sample.getPriority().toString() : "");
                    bean.setLabNumber(sample.getAccessionNumber() != null ? sample.getAccessionNumber() : "");
                    bean.setPatientId(patient != null ? getPatientDisplayId(patient) : "");
                    bean.setPatientName(getPatientName(patient));
                    bean.setPatientGuid(
                            patient != null ? StringUtils.defaultString(patientService.getGUID(patient)) : "");
                }

                bean.setOrderDate(analysis.getStartedDateForDisplay());
                bean.setTestSection(analysis.getTestSection() != null ? analysis.getTestSection().getId() : "");
                return bean;
            });

            if (pendingResult) {
                orderBean.setPendingResultCount(orderBean.getPendingResultCount() + 1);
            } else {
                orderBean.setPendingValidationCount(orderBean.getPendingValidationCount() + 1);
            }
        });
    }

    private String getPatientName(Patient patient) {
        if (patient == null || patient.getPerson() == null) {
            return "";
        }

        List<String> patientNameParts = new ArrayList<>();
        if (StringUtils.isNotBlank(patient.getPerson().getLastName())) {
            patientNameParts.add(patient.getPerson().getLastName().trim());
        }
        if (StringUtils.isNotBlank(patient.getPerson().getFirstName())) {
            patientNameParts.add(patient.getPerson().getFirstName().trim());
        }

        return String.join(", ", patientNameParts);
    }

    /**
     * Resolves the display patient identifier: SUBJECT (health ID from OpenMRS) is
     * primary; national ID is the fallback. Returns empty string when neither
     * exists.
     */
    private String getPatientDisplayId(Patient patient) {
        if (patient == null) {
            return "";
        }
        String id = patientService.getSubjectNumber(patient);
        if (org.apache.commons.lang3.StringUtils.isBlank(id)) {
            id = patientService.getNationalId(patient);
        }
        return org.apache.commons.lang3.StringUtils.defaultString(id);
    }

    private List<OrderDisplayBean> convertAnalysesToUserOrdersBean(List<Analysis> analyses) {
        List<OrderDisplayBean> userOrders = new ArrayList<>();
        Map<String, List<Analysis>> userOrdersMap = new HashMap<>();
        analyses.forEach(analysis -> {
            String systemUserId = analysis.getSampleItem().getSample().getSysUserId();
            if (userOrdersMap.containsKey(systemUserId)) {
                userOrdersMap.get(systemUserId).add(analysis);
            } else {
                List<Analysis> userAnalyses = new ArrayList<>();
                userAnalyses.add(analysis);
                userOrdersMap.put(systemUserId, userAnalyses);
            }
        });

        userOrdersMap.forEach((userId, analysisList) -> {
            OrderDisplayBean userOrderBean = new OrderDisplayBean();
            SystemUser user = systemUserService.get(userId);
            if (user != null) {
                userOrderBean.setId(userId);
                userOrderBean.setUserFirstName(user.getFirstName());
                userOrderBean.setUserLastName(user.getLastName());
                userOrderBean.setCountOfOrdersEntered(userOrdersMap.get(userId).size());
                userOrders.add(userOrderBean);
            }
        });
        return userOrders;
    }

    private List<OrderDisplayBean> getUserOrderBeans(List<Analysis> analyses, String userId) {
        Map<String, List<Analysis>> userOrdersMap = new HashMap<>();
        analyses.forEach(analysis -> {
            String systemUserId = analysis.getSampleItem().getSample().getSysUserId();
            if (userOrdersMap.containsKey(systemUserId)) {
                userOrdersMap.get(systemUserId).add(analysis);
            } else {
                List<Analysis> userAnalyses = new ArrayList<>();
                userAnalyses.add(analysis);
                userOrdersMap.put(systemUserId, userAnalyses);
            }
        });

        if (userOrdersMap.get(userId) != null) {
            return convertAnalysesToOrderBean(userOrdersMap.get(userId));
        }
        return new ArrayList<>();
    }

    private List<OrderDisplayBean> convertElectronicToOrderBean(List<ElectronicOrder> eOrders) {
        List<OrderDisplayBean> orderBeanList = new ArrayList<>();
        eOrders.forEach(eOrder -> {
            OrderDisplayBean orderBean = new OrderDisplayBean();
            orderBean.setId(eOrder.getId());
            orderBean.setPriority(eOrder.getPriority().toString());
            orderBean.setOrderDate(DateUtil.convertTimestampToStringDate(eOrder.getOrderTimestamp()));
            Sample sample = sampleService.getSampleByReferringId(eOrder.getExternalId());
            if (sample != null) {
                orderBean.setLabNumber(sample.getAccessionNumber());
            }

            Test test = null;
            try {
                IGenericClient fhirClient = fhirUtil.getFhirClient(fhirConfig.getLocalFhirStorePath());
                ServiceRequest serviceRequest = fhirClient.read().resource(ServiceRequest.class)
                        .withId(eOrder.getExternalId()).execute();
                for (Coding coding : serviceRequest.getCode().getCoding()) {
                    if (coding.hasSystem()) {
                        if (coding.getSystem().equalsIgnoreCase("http://loinc.org")) {
                            List<Test> tests = testService.getActiveTestsByLoinc(coding.getCode());
                            if (tests.size() != 0) {
                                test = tests.get(0);
                                break;
                            }
                        }
                    }
                }
            } catch (Exception e) {

            }
            if (test != null) {
                orderBean.setTestName(test.getLocalizedTestName().getLocalizedValue());
            }

            orderBean.setPatientId(getPatientDisplayId(eOrder.getPatient()));
            orderBeanList.add(orderBean);
        });

        return orderBeanList;
    }

    @GetMapping(value = "home-dashboard/metrics", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public DashBoardMetrics getDasBoardTiles() {

        DashBoardMetrics metrics = new DashBoardMetrics();
        java.sql.Date today = new java.sql.Date(System.currentTimeMillis());
        List<Analysis> finalizedToday = analysisService.getAnalysesCompletedOnByStatusId(today,
                iStatusService.getStatusID(AnalysisStatus.Finalized));
        DashBoardTile.TileType.stream().forEach(type -> {
            List<Integer> statusIdList;
            Set<Integer> statusIdSet;
            switch (type) {
            case ORDERS_IN_PROGRESS:
                statusIdList = new ArrayList<>();
                statusIdList.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.NotStarted)));
                metrics.setOrdersInProgress(analysisService.getCountOfAnalysesForStatusIds(statusIdList));
                break;
            case ORDERS_READY_FOR_VALIDATION:
                statusIdList = new ArrayList<>();
                statusIdList.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance)));
                metrics.setOrdersReadyForValidation(analysisService.getCountOfAnalysesForStatusIds(statusIdList));
                break;
            case ORDERS_COMPLETED_TODAY:
                statusIdList = new ArrayList<>();
                statusIdList.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.Finalized)));
                metrics.setOrdersCompletedToday(
                        analysisService.getCountOfAnalysisCompletedOnByStatusId(today, statusIdList));
                break;
            case ORDERS_PATIALLY_COMPLETED_TODAY:
                statusIdSet = new HashSet<>();
                statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
                statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.Finalized)));
                metrics.setPatiallyCompletedToday(
                        analysisService.getCountOfAnalysisStartedOnExcludedByStatusId(today, statusIdSet));
                break;

            case ORDERS_ENTERED_BY_USER_TODAY:
                statusIdSet = new HashSet<>();
                statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
                metrics.setOrderEnterdByUserToday(
                        analysisService.getCountOfAnalysisStartedOnExcludedByStatusId(today, statusIdSet));
                break;
            case ORDERS_REJECTED_TODAY:
                statusIdList = new ArrayList<>();
                statusIdList.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
                metrics.setOrdersRejectedToday(
                        analysisService.getCountOfAnalysisStartedOnByStatusId(today, statusIdList));
                break;
            case UN_PRINTED_RESULTS:
                metrics.setUnPritendResults(unprintedResults(finalizedToday).size());
                break;
            case INCOMING_ORDERS:
                List<Integer> estausIds = new ArrayList<>();
                estausIds.add(Integer.parseInt(iStatusService.getStatusID(ExternalOrderStatus.Entered)));
                estausIds.add(Integer.parseInt(iStatusService.getStatusID(ExternalOrderStatus.NonConforming)));
                metrics.setIncomigOrders(electronicOrderService.getCountOfElectronicOrdersByStatusList(estausIds));
                break;
            case AVERAGE_TURN_AROUND_TIME:
                metrics.setAverageTurnAroudTime(calculateAverageReceptionToValidationTime(finalizedToday));
                break;
            case DELAYED_TURN_AROUND:
                metrics.setDelayedTurnAround(analysesWithDelayedTurnAroundTime(finalizedToday).size());
                break;
            default:
                break;
            }
        });

        return metrics;
    }

    /**
     * Get the list of orders to be displayed on the dashboard. It will returna a
     * list of orders based on the type of the list in paginated manner.
     */
    @GetMapping(value = "home-dashboard/{listType}", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public PatientDashBoardForm getDashBoardDisplayList(HttpServletRequest request,
            @PathVariable DashBoardTile.TileType listType, @RequestParam(required = false) String systemUserId)
            throws InvocationTargetException, IllegalAccessException, NoSuchMethodException {

        PatientDashBoardForm response = new PatientDashBoardForm();
        PatientDashBoardPaging paging = new PatientDashBoardPaging();
        List<OrderDisplayBean> orderDisplayBeans = new ArrayList<>();

        String requestedPage = request.getParameter("page");
        if (GenericValidator.isBlankOrNull(requestedPage)) {
            orderDisplayBeans = retreiveOrders(listType, systemUserId);

            // All the orders retreived are fed into paging to return the first page of the
            // list.
            paging.setDatabaseResults(request, response, orderDisplayBeans);
        } else {
            int requestedPageNumber = Integer.parseInt(requestedPage);

            // Sets the requested page in the response.
            paging.page(request, response, requestedPageNumber);
        }

        return response;
    }

    @GetMapping(value = "home-dashboard/ORDERS-Grouped", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public PatientDashBoardForm getGroupedOrders(HttpServletRequest request)
            throws InvocationTargetException, IllegalAccessException, NoSuchMethodException {

        PatientDashBoardForm response = new PatientDashBoardForm();
        PatientDashBoardPaging paging = new PatientDashBoardPaging();
        List<OrderDisplayBean> orderDisplayBeans = new ArrayList<>();

        String requestedPage = request.getParameter("page");
        if (GenericValidator.isBlankOrNull(requestedPage)) {
            List<Analysis> pendingResultAnalyses = analysisService
                    .getAnalysesForStatusId(iStatusService.getStatusID(AnalysisStatus.NotStarted));
            List<Analysis> pendingValidationAnalyses = analysisService
                    .getAnalysesForStatusId(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance));
            orderDisplayBeans = convertAnalysesToGroupedOrderBean(pendingResultAnalyses, pendingValidationAnalyses);

            paging.setDatabaseResults(request, response, orderDisplayBeans);
        } else {
            int requestedPageNumber = Integer.parseInt(requestedPage);

            paging.page(request, response, requestedPageNumber);
        }

        return response;
    }

    @GetMapping(value = "home-dashboard/VALIDATION-Grouped", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public PatientDashBoardForm getGroupedValidationOrders(HttpServletRequest request)
            throws InvocationTargetException, IllegalAccessException, NoSuchMethodException {

        PatientDashBoardForm response = new PatientDashBoardForm();
        PatientDashBoardPaging paging = new PatientDashBoardPaging();
        List<OrderDisplayBean> orderDisplayBeans = new ArrayList<>();

        String requestedPage = request.getParameter("page");
        if (GenericValidator.isBlankOrNull(requestedPage)) {
            List<Analysis> pendingValidationAnalyses = analysisService
                    .getAnalysesForStatusId(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance));
            orderDisplayBeans = convertAnalysesToGroupedOrderBean(new ArrayList<>(), pendingValidationAnalyses);

            paging.setDatabaseResults(request, response, orderDisplayBeans);
        } else {
            int requestedPageNumber = Integer.parseInt(requestedPage);

            paging.page(request, response, requestedPageNumber);
        }

        return response;
    }

    /**
     * Returns all grouped orders regardless of status (NotStarted,
     * TechnicalAcceptance, Finalized) so the dashboard can persist completed
     * records. Finalized orders are marked with completed=true so the frontend can
     * render a "Completed" badge.
     */
    @GetMapping(value = "home-dashboard/ORDERS-All-Grouped", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public PatientDashBoardForm getAllGroupedOrders(HttpServletRequest request)
            throws InvocationTargetException, IllegalAccessException, NoSuchMethodException {

        PatientDashBoardForm response = new PatientDashBoardForm();
        PatientDashBoardPaging paging = new PatientDashBoardPaging();
        List<OrderDisplayBean> orderDisplayBeans = new ArrayList<>();

        String requestedPage = request.getParameter("page");
        if (GenericValidator.isBlankOrNull(requestedPage)) {
            List<String> activeStatusIds = new ArrayList<>();
            activeStatusIds.add(iStatusService.getStatusID(AnalysisStatus.NotStarted));
            activeStatusIds.add(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance));

            List<String> finalizedStatusIds = new ArrayList<>();
            finalizedStatusIds.add(iStatusService.getStatusID(AnalysisStatus.Finalized));

            List<Analysis> activeAnalyses = analysisService.getAnalysesForStatusIds(activeStatusIds);
            List<Analysis> finalizedAnalyses = analysisService.getAnalysesForStatusIds(finalizedStatusIds);

            // Build grouped beans for active orders (pending result + pending validation)
            List<Analysis> pendingResult = new ArrayList<>();
            List<Analysis> pendingValidation = new ArrayList<>();
            if (activeAnalyses != null) {
                for (Analysis a : activeAnalyses) {
                    String statusId = a.getStatusId();
                    if (iStatusService.getStatusID(AnalysisStatus.NotStarted).equals(statusId)) {
                        pendingResult.add(a);
                    } else {
                        pendingValidation.add(a);
                    }
                }
            }
            orderDisplayBeans = convertAnalysesToGroupedOrderBean(pendingResult, pendingValidation);

            // Collect accession numbers already represented by active beans so we
            // can skip adding a duplicate finalized bean for mixed-state orders
            // (e.g. 24 finalized + 4 still pending in the same accession).
            Set<String> activeAccessions = new HashSet<>();
            for (OrderDisplayBean b : orderDisplayBeans) {
                if (b.getLabNumber() != null && !b.getLabNumber().trim().isEmpty()) {
                    activeAccessions.add(b.getLabNumber().trim());
                }
            }

            // Add finalized orders — only for accessions NOT already in the active list.
            if (finalizedAnalyses != null) {
                Map<String, OrderDisplayBean> finalizedMap = new LinkedHashMap<>();
                for (Analysis analysis : finalizedAnalyses) {
                    if (analysis == null)
                        continue;
                    org.openelisglobal.sample.valueholder.Sample sample = analysis.getSampleItem() != null
                            ? analysis.getSampleItem().getSample()
                            : null;
                    String labNumber = sample != null ? sample.getAccessionNumber() : null;
                    String key = labNumber != null ? labNumber : analysis.getId();

                    // Skip: this accession already has an active bean — no duplicate row needed
                    if (activeAccessions.contains(key)) {
                        continue;
                    }

                    finalizedMap.computeIfAbsent(key, k -> {
                        OrderDisplayBean bean = new OrderDisplayBean();
                        bean.setId(analysis.getId());
                        if (sample != null) {
                            org.openelisglobal.patient.valueholder.Patient patient = sampleHumanService
                                    .getPatientForSample(sample);
                            bean.setPriority(sample.getPriority() != null ? sample.getPriority().toString() : "");
                            bean.setLabNumber(sample.getAccessionNumber() != null ? sample.getAccessionNumber() : "");
                            bean.setPatientId(patient != null ? getPatientDisplayId(patient) : "");
                            bean.setPatientName(getPatientName(patient));
                            bean.setPatientGuid(
                                    patient != null ? StringUtils.defaultString(patientService.getGUID(patient)) : "");
                        }
                        bean.setOrderDate(analysis.getStartedDateForDisplay());
                        bean.setTestSection(analysis.getTestSection() != null ? analysis.getTestSection().getId() : "");
                        bean.setCompleted(true);
                        return bean;
                    });
                }
                orderDisplayBeans.addAll(finalizedMap.values());
            }

            // Build a map of accessionNumber -> sampleId from all analyses so we can
            // query the true total count per sample without N+1 calls.
            // We combine active + finalized to cover every accession in the result set.
            Map<String, String> accessionToSampleId = new LinkedHashMap<>();
            List<Analysis> allAnalyses = new ArrayList<>();
            if (activeAnalyses != null)
                allAnalyses.addAll(activeAnalyses);
            if (finalizedAnalyses != null)
                allAnalyses.addAll(finalizedAnalyses);
            for (Analysis a : allAnalyses) {
                if (a == null)
                    continue;
                org.openelisglobal.sample.valueholder.Sample s = a.getSampleItem() != null
                        ? a.getSampleItem().getSample()
                        : null;
                if (s != null && s.getAccessionNumber() != null && s.getId() != null) {
                    accessionToSampleId.putIfAbsent(s.getAccessionNumber().trim(), s.getId());
                }
            }

            // For each unique sample, get the real total count of ALL analyses
            // (any status: NotStarted, TechnicalAcceptance, Finalized, Rejected, etc.)
            // This is the one true number that never changes when a result is reverted.
            Map<String, Integer> accessionToTotalCount = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : accessionToSampleId.entrySet()) {
                List<Analysis> allForSample = analysisService.getAnalysesBySampleId(entry.getValue());
                accessionToTotalCount.put(entry.getKey(), allForSample != null ? allForSample.size() : 0);
            }

            // Apply the true total count to every bean
            for (OrderDisplayBean bean : orderDisplayBeans) {
                String key = bean.getLabNumber() != null ? bean.getLabNumber().trim() : "";
                Integer total = accessionToTotalCount.get(key);
                if (total != null) {
                    bean.setTestCount(total);
                }
            }

            paging.setDatabaseResults(request, response, orderDisplayBeans);
        } else {
            int requestedPageNumber = Integer.parseInt(requestedPage);
            paging.page(request, response, requestedPageNumber);
        }

        return response;
    }

    /**
     * Returns the list of orders based on the type of the list provided by the
     * getdashBoardDisplayList method.
     */
    private List<OrderDisplayBean> retreiveOrders(DashBoardTile.TileType listType, String systemUserId) {
        Set<Integer> statusIdSet;
        List<Analysis> analyses;
        java.sql.Timestamp startTimestamp = DateUtil
                .convertStringDateStringTimeToTimestamp(DateUtil.getCurrentDateAsText(), "00:00:00.0");
        java.sql.Timestamp endTimestamp = DateUtil
                .convertStringDateStringTimeToTimestamp(DateUtil.getCurrentDateAsText(), "23:59:59");
        switch (listType) {
        case ORDERS_IN_PROGRESS:
            analyses = analysisService.getAnalysesForStatusId(iStatusService.getStatusID(AnalysisStatus.NotStarted));
            return convertAnalysesToOrderBean(analyses);
        case ORDERS_READY_FOR_VALIDATION:
            analyses = analysisService
                    .getAnalysesForStatusId(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance));
            return convertAnalysesToOrderBean(analyses);
        case ORDERS_COMPLETED_TODAY:
            analyses = analysisService.getAnalysesCompletedOnByStatusId(DateUtil.getNowAsSqlDate(),
                    iStatusService.getStatusID(AnalysisStatus.Finalized));
            return convertAnalysesToOrderBean(analyses);
        case ORDERS_PATIALLY_COMPLETED_TODAY:
            statusIdSet = new HashSet<>();
            statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
            statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.Finalized)));
            analyses = analysisService.getAnalysisStartedOnExcludedByStatusId(DateUtil.getNowAsSqlDate(), statusIdSet);
            return convertAnalysesToOrderBean(analyses);
        case ORDERS_ENTERED_BY_USER_TODAY:
            statusIdSet = new HashSet<>();
            statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
            analyses = analysisService.getAnalysisStartedOnExcludedByStatusId(DateUtil.getNowAsSqlDate(), statusIdSet);
            return convertAnalysesToUserOrdersBean(analyses);
        case ORDERS_REJECTED_TODAY:
            analyses = analysisService.getAnalysisStartedOnRangeByStatusId(DateUtil.getNowAsSqlDate(),
                    DateUtil.getNowAsSqlDate(), iStatusService.getStatusID(AnalysisStatus.SampleRejected));
            return convertAnalysesToOrderBean(analyses);
        case UN_PRINTED_RESULTS:
            return convertAnalysesToOrderBean(unprintedResults());
        case INCOMING_ORDERS:
            List<Integer> estausIds = new ArrayList<>();
            estausIds.add(Integer.parseInt(iStatusService.getStatusID(ExternalOrderStatus.Entered)));
            estausIds.add(Integer.parseInt(iStatusService.getStatusID(ExternalOrderStatus.NonConforming)));
            List<ElectronicOrder> eOrders = electronicOrderService.getAllElectronicOrdersByStatusList(estausIds,
                    ElectronicOrder.SortOrder.STATUS_ID);
            return convertElectronicToOrderBean(eOrders);
        case AVERAGE_TURN_AROUND_TIME:
            return new ArrayList<>();
        case DELAYED_TURN_AROUND:
            return convertAnalysesToOrderBean(analysesWithDelayedTurnAroundTime());
        case ORDERS_FOR_USER:
            if (StringUtils.isNotBlank(systemUserId)) {
                statusIdSet = new HashSet<>();
                statusIdSet.add(Integer.parseInt(iStatusService.getStatusID(AnalysisStatus.SampleRejected)));
                analyses = analysisService.getAnalysisStartedOnExcludedByStatusId(DateUtil.getNowAsSqlDate(),
                        statusIdSet);
                return getUserOrderBeans(analyses, systemUserId);
            }
        }
        return new ArrayList<>();
    }

    @GetMapping(value = "home-dashboard/turn-around-time-metrics", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public AverageTimeDisplayBean getDasBoardAverageTurnAroundTime() {
        AverageTimeDisplayBean timeBean = new AverageTimeDisplayBean();
        timeBean.setReceptionToResult(calculateAverageReceptionToResultTime());
        timeBean.setReceptionToValidation(calculateAverageReceptionToValidationTime());
        timeBean.setResultToValidation(calculateAverageResultToValidationTime());
        return timeBean;
    }

    /**
     * Paginated endpoint for the dashboard "Samples Collected / On Going Orders"
     * right panel.
     *
     * <p>
     * Returns a page of grouped order beans (one row per accession number) covering
     * NotStarted, TechnicalAcceptance, and Finalized analyses — the same logical
     * dataset as {@code ORDERS-All-Grouped} but with true DB-level pagination
     * instead of session-based fake pagination.
     *
     * <p>
     * The old {@code ORDERS-All-Grouped} endpoint is completely untouched.
     *
     * <p>
     * Query parameters (all optional):
     * <ul>
     * <li>{@code page} – 1-based page number, defaults to 1</li>
     * <li>{@code pageSize} – records per page, defaults to 10, max 100</li>
     * </ul>
     *
     * <p>
     * Response shape:
     * 
     * <pre>
     * {
     *   "items":      [ ...OrderDisplayBean... ],
     *   "totalCount": 4821,
     *   "page":       1,
     *   "pageSize":   10,
     *   "totalPages": 483
     * }
     * </pre>
     */
    @GetMapping(value = "home-dashboard/grouped-orders/paged", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<PagedGroupedOrdersResponse> getGroupedOrdersPaged(
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "10") int pageSize,
            @RequestParam(required = false) String search, @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo) {

        // Collect all three status IDs that belong in this view:
        // NotStarted (pending result), TechnicalAcceptance (pending validation),
        // Finalized (completed). Same set as getAllGroupedOrders.
        List<String> allStatusIds = new ArrayList<>();
        allStatusIds.add(iStatusService.getStatusID(AnalysisStatus.NotStarted));
        allStatusIds.add(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance));
        allStatusIds.add(iStatusService.getStatusID(AnalysisStatus.Finalized));

        Timestamp from = parseDateToTimestampStart(dateFrom);
        Timestamp to = parseDateToTimestampStart(dateTo);

        // Get the page of distinct sample IDs from the service (2 DB queries total).
        AnalysisService.PagedSampleIds pagedIds = analysisService.getPagedSampleIdsForStatuses(allStatusIds, page,
                pageSize, search, from, to);

        List<String> sampleIds = pagedIds.getSampleIds();
        List<OrderDisplayBean> items = new ArrayList<>();

        if (!sampleIds.isEmpty()) {
            String notStartedId = iStatusService.getStatusID(AnalysisStatus.NotStarted);
            String techAcceptanceId = iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance);
            String finalizedId = iStatusService.getStatusID(AnalysisStatus.Finalized);

            List<Analysis> pageAnalyses = analysisService.getAnalysesForSampleIdsAndStatusIds(sampleIds, allStatusIds);

            List<Analysis> pendingResult = new ArrayList<>();
            List<Analysis> pendingValidation = new ArrayList<>();
            List<Analysis> pageFinalizedAnalyses = new ArrayList<>();
            for (Analysis a : pageAnalyses) {
                if (a == null) {
                    continue;
                }
                if (notStartedId.equals(a.getStatusId())) {
                    pendingResult.add(a);
                } else if (techAcceptanceId.equals(a.getStatusId())) {
                    pendingValidation.add(a);
                } else if (finalizedId.equals(a.getStatusId())) {
                    pageFinalizedAnalyses.add(a);
                }
            }

            // Build grouped beans for active orders (reuses existing private method)
            items = convertAnalysesToGroupedOrderBean(pendingResult, pendingValidation);

            // Track active accessions to avoid duplicate rows for mixed-state orders
            Set<String> activeAccessions = new HashSet<>();
            for (OrderDisplayBean b : items) {
                if (b.getLabNumber() != null && !b.getLabNumber().trim().isEmpty()) {
                    activeAccessions.add(b.getLabNumber().trim());
                }
            }

            // Add finalized-only accessions (same dedup logic as getAllGroupedOrders)
            if (!pageFinalizedAnalyses.isEmpty()) {
                Map<String, OrderDisplayBean> finalizedMap = new LinkedHashMap<>();
                for (Analysis analysis : pageFinalizedAnalyses) {
                    if (analysis == null)
                        continue;
                    Sample sample = analysis.getSampleItem() != null ? analysis.getSampleItem().getSample() : null;
                    String labNumber = sample != null ? sample.getAccessionNumber() : null;
                    String key = labNumber != null ? labNumber : analysis.getId();

                    if (activeAccessions.contains(key))
                        continue;

                    finalizedMap.computeIfAbsent(key, k -> {
                        OrderDisplayBean bean = new OrderDisplayBean();
                        bean.setId(analysis.getId());
                        if (sample != null) {
                            Patient patient = sampleHumanService.getPatientForSample(sample);
                            bean.setPriority(sample.getPriority() != null ? sample.getPriority().toString() : "");
                            bean.setLabNumber(sample.getAccessionNumber() != null ? sample.getAccessionNumber() : "");
                            bean.setPatientId(patient != null ? getPatientDisplayId(patient) : "");
                            bean.setPatientName(getPatientName(patient));
                            bean.setPatientGuid(
                                    patient != null ? StringUtils.defaultString(patientService.getGUID(patient)) : "");
                        }
                        bean.setOrderDate(analysis.getStartedDateForDisplay());
                        bean.setTestSection(analysis.getTestSection() != null ? analysis.getTestSection().getId() : "");
                        bean.setCompleted(true);
                        return bean;
                    });
                }
                items.addAll(finalizedMap.values());
            }

            // Apply true total test count per sample in a single grouped query
            Map<String, String> accessionToSampleId = buildAccessionToSampleIdMap(pageAnalyses);
            applyTotalTestCounts(items, sampleIds, accessionToSampleId);
            sortItemsBySampleIdOrder(items, sampleIds, accessionToSampleId);
        }

        PagedGroupedOrdersResponse response = new PagedGroupedOrdersResponse(items, pagedIds.getTotalCount(),
                pagedIds.getPage(), pagedIds.getPageSize(), pagedIds.getTotalPages());

        return ResponseEntity.ok(response);
    }

    /**
     * Paginated endpoint for the "Orders Ready for Validation" dashboard tile.
     *
     * <p>
     * Returns only {@link AnalysisStatus#TechnicalAcceptance} analyses, grouped by
     * accession number — the same set as the legacy {@code VALIDATION-Grouped}
     * session endpoint, but served page-by-page without loading everything into the
     * HTTP session.
     *
     * <p>
     * Query parameters (all optional):
     * <ul>
     * <li>{@code page} – 1-based page number, defaults to 1</li>
     * <li>{@code pageSize} – records per page, defaults to 10, max 100</li>
     * </ul>
     *
     * <p>
     * Response shape is identical to {@code grouped-orders/paged}.
     */
    @GetMapping(value = "home-dashboard/validation-orders/paged", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<PagedGroupedOrdersResponse> getValidationOrdersPaged(
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "10") int pageSize,
            @RequestParam(required = false) String search, @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo) {

        // Only TechnicalAcceptance — same as the legacy VALIDATION-Grouped endpoint.
        List<String> statusIds = new ArrayList<>();
        statusIds.add(iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance));

        Timestamp from = parseDateToTimestampStart(dateFrom);
        Timestamp to = parseDateToTimestampStart(dateTo);

        // Page of distinct sample IDs (2 DB queries: count + page).
        AnalysisService.PagedSampleIds pagedIds = analysisService.getPagedSampleIdsForStatuses(statusIds, page,
                pageSize, search, from, to);

        List<String> sampleIds = pagedIds.getSampleIds();
        List<OrderDisplayBean> items = new ArrayList<>();

        if (!sampleIds.isEmpty()) {
            List<Analysis> pageAnalyses = analysisService.getAnalysesForSampleIdsAndStatusIds(sampleIds, statusIds);

            // All analyses on this page are pending-validation — no pendingResult split
            // needed.
            List<Analysis> pendingResult = new ArrayList<>();
            items = convertAnalysesToGroupedOrderBean(pendingResult, pageAnalyses);

            Map<String, String> accessionToSampleId = buildAccessionToSampleIdMap(pageAnalyses);
            applyTotalTestCounts(items, sampleIds, accessionToSampleId);
            sortItemsBySampleIdOrder(items, sampleIds, accessionToSampleId);
        }

        PagedGroupedOrdersResponse response = new PagedGroupedOrdersResponse(items, pagedIds.getTotalCount(),
                pagedIds.getPage(), pagedIds.getPageSize(), pagedIds.getTotalPages());

        return ResponseEntity.ok(response);
    }

    @GetMapping(value = "home-dashboard/workflow-summary", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<AnalysisService.WorkflowSummary> getWorkflowSummary(
            @RequestParam(required = false) String dateFrom, @RequestParam(required = false) String dateTo) {
        String notStartedId = iStatusService.getStatusID(AnalysisStatus.NotStarted);
        String techAcceptanceId = iStatusService.getStatusID(AnalysisStatus.TechnicalAcceptance);
        String finalizedId = iStatusService.getStatusID(AnalysisStatus.Finalized);

        List<String> allStatusIds = new ArrayList<>();
        allStatusIds.add(notStartedId);
        allStatusIds.add(techAcceptanceId);
        allStatusIds.add(finalizedId);

        Timestamp from = parseDateToTimestampStart(dateFrom);
        Timestamp to = parseDateToTimestampStart(dateTo);

        AnalysisService.WorkflowSummary summary = analysisService.getWorkflowSummary(allStatusIds, notStartedId,
                techAcceptanceId, from, to);
        return ResponseEntity.ok(summary);
    }

    private Timestamp parseDateToTimestampStart(String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(isoDate.trim());
            return Timestamp.valueOf(date.atTime(LocalTime.MIDNIGHT));
        } catch (DateTimeParseException e) {
            org.openelisglobal.common.log.LogEvent.logWarn(this.getClass().getSimpleName(), "parseDateToTimestampStart",
                    "Invalid date param '" + isoDate + "', ignoring");
            return null;
        }
    }

    private Map<String, String> buildAccessionToSampleIdMap(List<Analysis> analyses) {
        Map<String, String> accessionToSampleId = new LinkedHashMap<>();
        for (Analysis a : analyses) {
            if (a == null) {
                continue;
            }
            Sample s = a.getSampleItem() != null ? a.getSampleItem().getSample() : null;
            if (s != null && s.getAccessionNumber() != null && s.getId() != null) {
                accessionToSampleId.putIfAbsent(s.getAccessionNumber().trim(), s.getId());
            }
        }
        return accessionToSampleId;
    }

    private void applyTotalTestCounts(List<OrderDisplayBean> items, List<String> sampleIds,
            Map<String, String> accessionToSampleId) {
        Map<String, Integer> sampleIdToTotalCount = analysisService.getAnalysisCountBySampleIds(sampleIds);
        for (OrderDisplayBean bean : items) {
            String key = bean.getLabNumber() != null ? bean.getLabNumber().trim() : "";
            String sampleId = accessionToSampleId.get(key);
            Integer total = sampleId != null ? sampleIdToTotalCount.get(sampleId) : null;
            if (total != null) {
                bean.setTestCount(total);
            }
        }
    }

    private void sortItemsBySampleIdOrder(List<OrderDisplayBean> items, List<String> orderedSampleIds,
            Map<String, String> accessionToSampleId) {
        Map<String, Integer> rankBySampleId = new HashMap<>();
        for (int i = 0; i < orderedSampleIds.size(); i++) {
            rankBySampleId.putIfAbsent(orderedSampleIds.get(i), i);
        }
        items.sort((a, b) -> {
            String sampleIdA = a.getLabNumber() != null ? accessionToSampleId.get(a.getLabNumber().trim()) : null;
            String sampleIdB = b.getLabNumber() != null ? accessionToSampleId.get(b.getLabNumber().trim()) : null;
            int rankA = sampleIdA != null ? rankBySampleId.getOrDefault(sampleIdA, Integer.MAX_VALUE)
                    : Integer.MAX_VALUE;
            int rankB = sampleIdB != null ? rankBySampleId.getOrDefault(sampleIdB, Integer.MAX_VALUE)
                    : Integer.MAX_VALUE;
            return Integer.compare(rankA, rankB);
        });
    }

    /** Response envelope for the paginated grouped-orders endpoint. */
    public static class PagedGroupedOrdersResponse {
        private final List<OrderDisplayBean> items;
        private final long totalCount;
        private final int page;
        private final int pageSize;
        private final int totalPages;

        public PagedGroupedOrdersResponse(List<OrderDisplayBean> items, long totalCount, int page, int pageSize,
                int totalPages) {
            this.items = items;
            this.totalCount = totalCount;
            this.page = page;
            this.pageSize = pageSize;
            this.totalPages = totalPages;
        }

        public List<OrderDisplayBean> getItems() {
            return items;
        }

        public long getTotalCount() {
            return totalCount;
        }

        public int getPage() {
            return page;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getTotalPages() {
            return totalPages;
        }
    }
}
