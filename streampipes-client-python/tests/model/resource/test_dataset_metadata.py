#
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#    http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#
import json
from unittest import TestCase

from streampipes.model.container import Datasets

DATASET_METADATA_RESPONSE: list[dict] = [
    {
        "@class": "org.apache.streampipes.model.dataset.DatasetMetadata",
        "elementId": "abc",
        "measureName": "flowrate",
        "timestampField": "s0::timestamp",
        "eventSchema": {"eventProperties": []},
        "pipelineId": "p1",
        "pipelineName": "pipe",
        "schemaVersion": "1.1",
        "schemaUpdateStrategy": "UPDATE_SCHEMA",
        "retentionTime": None,
    }
]


class TestDatasetMetadata(TestCase):
    def test_parses_storage_name(self):
        response = [{**DATASET_METADATA_RESPONSE[0], "measureName": "renamed", "storageName": "flowrate"}]
        datasets = Datasets.from_json(json.dumps(response))

        self.assertEqual("renamed", datasets[0].measure_name)
        self.assertEqual("flowrate", datasets[0].storage_name)
        self.assertEqual("flowrate", datasets[0].to_dict()["storageName"])
        self.assertIn("storage_name", datasets.to_pandas().columns)

    def test_parses_response_without_storage_name(self):
        datasets = Datasets.from_json(json.dumps(DATASET_METADATA_RESPONSE))

        self.assertIsNone(datasets[0].storage_name)

    def test_parses_description(self):
        response = [{**DATASET_METADATA_RESPONSE[0], "description": "Sensor data of hall 3"}]
        datasets = Datasets.from_json(json.dumps(response))

        self.assertEqual("Sensor data of hall 3", datasets[0].description)
        self.assertEqual("Sensor data of hall 3", datasets[0].to_dict()["description"])
        self.assertIn("description", datasets.to_pandas().columns)

    def test_parses_response_without_description(self):
        datasets = Datasets.from_json(json.dumps(DATASET_METADATA_RESPONSE))

        self.assertIsNone(datasets[0].description)
