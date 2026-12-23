/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

import { OverviewExport } from '../../../../projects/streampipes/platform-services/src/lib/model/gen/streampipes-model';
import { PipelineBuilder } from '../../../support/builder/PipelineBuilder';
import { PipelineElementBuilder } from '../../../support/builder/PipelineElementBuilder';
import { ChartUtils } from '../../../support/utils/chart/ChartUtils';
import { ConfigurationBtns } from '../../../support/utils/configuration/ConfigurationBtns';
import { ConfigurationUtils } from '../../../support/utils/configuration/ConfigurationUtils';
import { ConnectUtils } from '../../../support/utils/connect/ConnectUtils';
import { PipelineUtils } from '../../../support/utils/pipeline/PipelineUtils';
import { PrepareTestDataUtils } from '../../../support/utils/PrepareTestDataUtils';
import { UserUtils } from '../../../support/utils/UserUtils';

describe('Admin overview export', () => {
    const adapterName = 'Overview export simulator';
    const pipelineName = 'Overview export pipeline';
    const chartName = 'Overview export chart';
    const dashboardName = 'Overview export dashboard';
    const exportFileName = 'streampipes-overview-export.json';

    const expectIsoTimestamp = (
        epochMs: number,
        formatted: string | undefined,
    ) => {
        expect(epochMs).to.be.a('number').and.to.be.greaterThan(0);
        expect(formatted).to.be.a('string');
        expect(formatted).to.match(
            /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,3})?Z$/,
        );
        expect(new Date(formatted!).getTime()).to.equal(
            new Date(epochMs).getTime(),
        );
    };

    before('Setup resources', () => {
        cy.initStreamPipesTest();
        ConnectUtils.addMachineDataSimulator(adapterName, false, '1000');

        const pipelineInput = PipelineBuilder.create(pipelineName)
            .addSource(adapterName)
            .addSink(
                PipelineElementBuilder.create('dataset')
                    .addInput('input', 'db_measurement', 'overview_export_sink')
                    .build(),
            )
            .build();
        PipelineUtils.addPipeline(pipelineInput);

        PrepareTestDataUtils.loadDataIntoDataLake(
            'dataDownloadDialog/input.json',
            'json_array',
        );
        ChartUtils.createTableChart(PrepareTestDataUtils.dataName);
        ChartUtils.saveChartConfiguration(false, false, chartName);
        ChartUtils.createNewDashboard(dashboardName);

        UserUtils.addUser(UserUtils.userWithAdapterAndPipelineAdminRights);
    });

    beforeEach('Prepare export page', () => {
        cy.removeDownloadDirectory();
        cy.login();
        ConfigurationUtils.goToConfigurationExport();
    });

    it('exports resource overview with human-readable timestamps and without adapter config by default', () => {
        ConfigurationBtns.includeAdapterConfigCheckbox().should(
            'not.be.checked',
        );

        cy.intercept('GET', '**/api/v2/export/overview*').as('overviewExport');
        ConfigurationUtils.triggerOverviewExport(false);

        cy.wait('@overviewExport').then(interception => {
            expect(interception.request.url).to.include(
                'includeAdapterConfig=false',
            );
            expect(interception.response?.statusCode).to.equal(200);
        });

        const downloadsFolder = Cypress.config('downloadsFolder');
        cy.readFile(`${downloadsFolder}/${exportFileName}`).then(
            (overview: OverviewExport) => {
                expectIsoTimestamp(
                    overview.generatedAt,
                    overview.generatedAtFormatted,
                );

                const adapter = overview.adapters.find(
                    entry => entry.name === adapterName,
                );
                expect(adapter).to.not.equal(undefined);
                expect(adapter!.owner).to.equal(UserUtils.adminUser.email);
                expect(adapter!.adapterType).to.equal(
                    'org.apache.streampipes.connect.iiot.adapters.simulator.machine',
                );
                expect(adapter!.running).to.equal(true);
                expectIsoTimestamp(
                    adapter!.createdAt,
                    adapter!.createdAtFormatted,
                );
                expect(adapter).to.not.have.property('securityMode');
                expect(adapter).to.not.have.property('securityPolicy');
                expect(adapter).to.not.have.property('configuration');

                const pipeline = overview.pipelines.find(
                    entry => entry.name === pipelineName,
                );
                expect(pipeline).to.not.equal(undefined);
                expect(pipeline!.owner).to.equal(UserUtils.adminUser.email);
                expectIsoTimestamp(
                    pipeline!.createdAt,
                    pipeline!.createdAtFormatted,
                );

                const chart = overview.charts.find(
                    entry => entry.name === chartName,
                );
                expect(chart).to.not.equal(undefined);
                expect(chart!.owner).to.equal(UserUtils.adminUser.email);
                expect(chart!.widgetType).to.be.a('string');
                expectIsoTimestamp(chart!.createdAt, chart!.createdAtFormatted);

                const dashboard = overview.dashboards.find(
                    entry => entry.name === dashboardName,
                );
                expect(dashboard).to.not.equal(undefined);
                expect(dashboard!.owner).to.equal(UserUtils.adminUser.email);
                expect(dashboard!.widgetCount).to.equal(0);
                expectIsoTimestamp(
                    dashboard!.createdAt,
                    dashboard!.createdAtFormatted,
                );
            },
        );
    });

    it('includes generic adapter configuration values when the checkbox is enabled', () => {
        cy.intercept('GET', '**/api/v2/export/overview*').as(
            'overviewExportWithConfig',
        );
        ConfigurationUtils.triggerOverviewExport(true);

        cy.wait('@overviewExportWithConfig').then(interception => {
            expect(interception.request.url).to.include(
                'includeAdapterConfig=true',
            );
            expect(interception.response?.statusCode).to.equal(200);
        });

        const downloadsFolder = Cypress.config('downloadsFolder');
        cy.readFile(`${downloadsFolder}/${exportFileName}`).then(
            (overview: OverviewExport) => {
                const adapter = overview.adapters.find(
                    entry => entry.name === adapterName,
                );
                expect(adapter).to.not.equal(undefined);
                expect(adapter).to.not.have.property('securityMode');
                expect(adapter).to.not.have.property('securityPolicy');
                expect(adapter!.configuration).to.be.an('object');
                expect(adapter!.configuration['wait-time-ms']).to.equal('1000');
                expect(adapter!.configuration.numberOfSensors).to.equal('1');
                expect(
                    adapter!.configuration['selected-simulator-option'],
                ).to.be.a('string');
            },
        );
    });

    it('denies access to the overview export endpoint for non-admin users', () => {
        cy.request('POST', '/streampipes-backend/api/v2/auth/login', {
            username: UserUtils.userWithAdapterAndPipelineAdminRights.email,
            password: UserUtils.userWithAdapterAndPipelineAdminRights.password,
        }).then(loginRes => {
            cy.request({
                method: 'GET',
                url: '/streampipes-backend/api/v2/export/overview',
                headers: {
                    Authorization: `Bearer ${loginRes.body.accessToken}`,
                },
                failOnStatusCode: false,
            }).then(res => {
                expect(res.status).to.equal(403);
            });
        });
    });

    it('denies access to the overview export endpoint for unauthenticated requests', () => {
        cy.clearCookies();
        cy.request({
            method: 'GET',
            url: '/streampipes-backend/api/v2/export/overview',
            failOnStatusCode: false,
        }).then(res => {
            expect(res.status).to.equal(401);
        });
    });
});
