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

import { ChartBtns } from '../../../support/utils/chart/ChartBtns';
import { ChartUtils } from '../../../support/utils/chart/ChartUtils';
import { PrepareTestDataUtils } from '../../../support/utils/PrepareTestDataUtils';

const testView1 = 'TestView1';
const testView2 = 'TestView2';

describe('Test if chart configuration is updated correctly', () => {
    beforeEach('Setup Test', () => {
        ChartUtils.initDataLakeTests();

        // Create first time series chart
        ChartUtils.createTimeSeriesChart(PrepareTestDataUtils.dataName);

        ChartUtils.saveChartConfiguration(false, false, testView1);

        ChartUtils.checkAmount(1);
        // Create second time series chart
        ChartUtils.createTimeSeriesChart(PrepareTestDataUtils.dataName);
        ChartUtils.saveChartConfiguration(false, false, testView2);
    });

    it('switches the first series from line to scatter and back', () => {
        ChartUtils.editChart(testView1);
        ChartUtils.openVisualizationConfig();
        ChartBtns.timeSeriesConfigToggle().first().click();
        ChartUtils.selectTimeSeriesType('Scatter');
        ChartUtils.selectTimeSeriesType('Line');
    });
});
