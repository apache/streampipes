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

import { TopologyBtns } from './TopologyBtns';

export class TopologyUtils {
    public static goToTopology() {
        cy.visit('#/topology');
        TopologyBtns.graph().should('be.visible');
    }

    public static selectNode(type: string, label: string) {
        TopologyBtns.nodesOfType(type).contains(label).click();
        TopologyBtns.detailsLabel().should('have.text', label);
    }

    public static goToFindings() {
        cy.visit('#/topology/findings');
        TopologyBtns.findings().should('be.visible');
    }
}
