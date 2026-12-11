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

package org.apache.streampipes.processors.geo.jvm.jts.processor.validation;

import org.apache.streampipes.extensions.api.extractor.IParameterExtractor;
import org.apache.streampipes.model.runtime.Event;
import org.apache.streampipes.model.schema.PropertyScope;
import org.apache.streampipes.processors.geo.jvm.jts.helper.SpGeometryBuilder;
import org.apache.streampipes.sdk.builder.StreamRequirementsBuilder;
import org.apache.streampipes.sdk.helpers.CollectedStreamRequirements;
import org.apache.streampipes.sdk.helpers.EpRequirements;
import org.apache.streampipes.sdk.helpers.Labels;

import org.locationtech.jts.geom.Geometry;

public record GeometryValidationInput(String geometrySelector, String epsgSelector) {

  public static final String GEOM_KEY = "geom-key";
  public static final String EPSG_KEY = "epsg-key";

  public static CollectedStreamRequirements requirements() {
    return StreamRequirementsBuilder.create()
        .requiredPropertyWithUnaryMapping(
            EpRequirements.semanticTypeReq("http://www.opengis.net/ont/geosparql#Geometry"),
            Labels.withId(GEOM_KEY),
            PropertyScope.MEASUREMENT_PROPERTY
        )
        .requiredPropertyWithUnaryMapping(
            EpRequirements.semanticTypeReq("http://data.ign.fr/def/ignf#CartesianCS"),
            Labels.withId(EPSG_KEY),
            PropertyScope.MEASUREMENT_PROPERTY
        )
        .build();
  }

  public static GeometryValidationInput from(IParameterExtractor extractor) {
    return new GeometryValidationInput(extractor.mappingPropertyValue(GEOM_KEY),
        extractor.mappingPropertyValue(EPSG_KEY));
  }

  public Geometry readGeometry(Event event) {
    String wkt = event.getFieldBySelector(geometrySelector).getAsPrimitive().getAsString();
    Integer epsg = event.getFieldBySelector(epsgSelector).getAsPrimitive().getAsInt();
    return SpGeometryBuilder.createSPGeom(wkt, epsg);
  }
}
