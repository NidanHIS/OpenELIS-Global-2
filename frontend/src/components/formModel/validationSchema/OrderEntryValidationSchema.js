import * as Yup from "yup";
import CreatePatientValidationSchema from "./CreatePatientValidationShema";

const OrderEntryValidationSchema = Yup.object().shape({
  sampleXML: Yup.string().required("Sample is required"),
  patientProperties: CreatePatientValidationSchema,
  sampleOrderItems: Yup.object()
    .shape({
      labNo: Yup.string().required("Sample Lab Number is required"),
      referringSiteName: Yup.string(),
      referringSiteId: Yup.string(),
      providerLastName: Yup.string().required(
        "Requester Last Name is required",
      ),
      providerFirstName: Yup.string().required(
        "Requester First Name is required",
      ),
      providerEmail: Yup.string().email("Invalid Email"),
      // Required for new manual orders. Optional only when coming from an
      // external order (externalOrderNumber is set — the backend auto-generates
      // the sample number in that path). Generated (AUTO) numbers are 4-digit
      // display (xxxx) or 10-digit stored (YYMMDDxxxx); typed (MANUAL) numbers
      // are exactly 5 digits. Mirrors SampleNumberUtil.isValidForType.
      sampleNumber: Yup.string()
        .nullable()
        .test(
          "sample-number-shape",
          "Manual sample numbers must be exactly 5 digits (e.g. 00001)",
          function (value) {
            if (!value) return true;
            const number = String(value).trim();
            const type = this.parent?.sampleNumberType;
            const autoShape = /^(\d{4}|\d{10})$/;
            const isAuto = type === "AUTO" || (!type && autoShape.test(number));
            return isAuto ? autoShape.test(number) : /^\d{5}$/.test(number);
          },
        )
        .when("externalOrderNumber", {
          is: (externalOrderNumber) =>
            !externalOrderNumber || externalOrderNumber.trim() === "",
          then: (schema) =>
            schema.required(
              "Sample number is required — click Generate or enter one manually",
            ),
          otherwise: (schema) => schema.nullable(),
        }),
      sampleNumberType: Yup.string()
        .nullable()
        .oneOf(["AUTO", "MANUAL", null, ""]),
    })
    .test("referringSiteName", "Referring Site is required", function (value) {
      const { referringSiteName, referringSiteId } = value || {};
      return !!referringSiteName || !!referringSiteId;
    }),
});

export default OrderEntryValidationSchema;
