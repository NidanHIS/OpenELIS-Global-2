import React, { useContext } from "react";
import { Grid, Column, Section, Tag } from "@carbon/react";
import { FormattedMessage } from "react-intl";
import Avatar from "react-avatar";
import { openPatientResults } from "./searchService";
import { ConfigurationContext } from "../Layout";

const SearchOutput = ({
  patientData,
  hasMore = false,
  className = "patientHead",
}) => {
  const { configurationProperties } = useContext(ConfigurationContext);

  return (
    <div>
      {patientData.map((patient) => {
        return (
          <Column lg={16} md={8} sm={4} key={patient.patientID}>
            <Section>
              <div>
                <Grid
                  className="patientHead"
                  onClick={() => openPatientResults(patient.patientID)}
                >
                  <Column lg={2} md={1}>
                    <div role="img">
                      <Avatar
                        alt="Patient avatar"
                        color="rgba(0,0,0,0)"
                        name={[
                          patient.firstName,
                          patient.middleName,
                          patient.lastName,
                        ]
                          .filter(Boolean)
                          .join(" ")
                          .trim()}
                        src={""}
                        size={patient.referringFacility ? "50" : "40"}
                        textSizeRatio={2}
                        style={{
                          backgroundImage: `url('/images/patient-background.svg')`,
                          marginTop: "5px",
                        }}
                      />
                    </div>
                  </Column>
                  <Column lg={14} md={7} sm={3}>
                    <div className="tags">
                      <span className="patient-name-search">
                        <b>
                          {[
                            patient.firstName,
                            patient.middleName,
                            patient.lastName,
                          ]
                            .filter(Boolean)
                            .join(" ")
                            .trim()}
                        </b>
                      </span>
                      <span>
                        {" "}
                        {patient.gender === "M" ? (
                          <>
                            ♂ <FormattedMessage id="patient.male" />
                          </>
                        ) : patient.gender === "F" ? (
                          <>
                            ♀ <FormattedMessage id="patient.female" />
                          </>
                        ) : (
                          <FormattedMessage id="patient.gender.unknown" />
                        )}{" "}
                        {patient.age || patient.dob}
                      </span>
                    </div>
                    <div className="tags">
                      {patient.subjectNumber && (
                        <Tag size="md" type="blue">
                          <FormattedMessage id="patient.subject.number" /> :{" "}
                          <strong>{patient.subjectNumber}</strong>
                        </Tag>
                      )}
                      {patient.nationalId && (
                        <Tag size="md" type="blue">
                          <FormattedMessage id="patient.natioanalid" /> :{" "}
                          <strong>{patient.nationalId}</strong>
                        </Tag>
                      )}
                      {patient.contactPhone && (
                        <Tag size="md" type="blue">
                          <FormattedMessage
                            id="patient.label.primaryphone"
                            defaultMessage="Primary phone"
                            values={{ PHONE_FORMAT: "" }}
                          />
                          {": "}
                          <strong>{patient.contactPhone}</strong>
                        </Tag>
                      )}
                    </div>
                  </Column>
                </Grid>
              </div>
            </Section>
          </Column>
        );
      })}
      {hasMore && (
        <div
          className="search-quick-refine-hint"
          style={{
            padding: "0.5rem 0.75rem",
            fontSize: "0.8rem",
            color: "#525252",
            textAlign: "center",
          }}
        >
          <FormattedMessage
            id="search.quick.refineHint"
            values={{ count: patientData.length }}
          />
        </div>
      )}
    </div>
  );
};

export default SearchOutput;
