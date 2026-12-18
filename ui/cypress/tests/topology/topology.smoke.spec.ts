/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

import { ConnectUtils } from '../../support/utils/connect/ConnectUtils';
import { PipelineUtils } from '../../support/utils/pipeline/PipelineUtils';
import { TopologyBtns } from '../../support/utils/topology/TopologyBtns';
import { TopologyUtils } from '../../support/utils/topology/TopologyUtils';

describe('Topology', () => {
    beforeEach('Setup Test', () => {
        cy.initStreamPipesTest();
    });

    it('shows how an adapter feeds a pipeline and a dataset', () => {
        ConnectUtils.addMachineDataSimulator('topology-simulator', true);
        TopologyUtils.goToTopology();

        TopologyBtns.nodesOfType('adapter').should(
            'contain',
            'topology-simulator',
        );
        TopologyBtns.nodesOfType('pipeline').should('have.length.at.least', 1);
        TopologyBtns.nodesOfType('dataset').should('have.length.at.least', 1);

        TopologyUtils.selectNode('adapter', 'topology-simulator');
        TopologyBtns.showImpact().click();

        TopologyBtns.impact().should('contain', 'topology-simulator');
        TopologyBtns.impact().find('tr').should('have.length.at.least', 3);
    });

    it('switches to the endpoints tab', () => {
        ConnectUtils.addMachineDataSimulator('topology-simulator', true);
        TopologyUtils.goToTopology();
        cy.url().should('include', '#/topology/graph');

        cy.visit('#/topology/endpoints');
        TopologyBtns.endpoints().should('be.visible');
        // the machine simulator reports no endpoints
        cy.dataCy('topology-endpoints-empty').should('be.visible');
    });

    it('reports a running pipeline whose adapter was stopped', () => {
        // Managed output pipelines stop with the adapter. An independent pipeline keeps running.
        const pipelineName = 'Independent pipeline';
        const adapterName = 'topology-simulator';
        PipelineUtils.addSampleAdapterAndPipeline(pipelineName, adapterName);
        TopologyUtils.goToFindings();
        TopologyBtns.findingsEmpty().should('be.visible');

        ConnectUtils.goToConnect();
        ConnectUtils.stopAdapterAndWaitForStateTransition();

        TopologyUtils.goToFindings();
        TopologyBtns.findingsOfRule('broken-chain')
            .should('have.length', 1)
            .closest('tr')
            .should('contain', pipelineName)
            .and('contain', adapterName);
    });

    it('dims resources that do not match the search', () => {
        ConnectUtils.addMachineDataSimulator('topology-simulator', true);
        TopologyUtils.goToTopology();

        // the connector app id is an adapter attribute; pipeline and dataset names contain the adapter name
        TopologyBtns.search().type('simulator.machine');

        TopologyBtns.nodesOfType('adapter').should(
            'not.have.class',
            'topology-node--dimmed',
        );
        TopologyBtns.nodesOfType('pipeline').should(
            'have.class',
            'topology-node--dimmed',
        );
        TopologyBtns.nodesOfType('dataset').should(
            'have.class',
            'topology-node--dimmed',
        );
    });
});
