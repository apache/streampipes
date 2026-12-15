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

import { UserBtns } from '../../support/utils/user/UserBtns';
import { UserUtils } from '../../support/utils/UserUtils';
import { UserRole } from '../../../src/app/core/auth/user-role.enum';

describe('Admin password edits', () => {
    it('replaces the local user’s login password from the edit panel', () => {
        cy.initStreamPipesTest();
        const user = UserUtils.createUser(
            'password-edit',
            UserRole.ROLE_PIPELINE_USER,
        );
        const newPassword = 'updated-test-password';

        UserUtils.editPassword(user, newPassword);

        cy.logout();
        cy.intercept('POST', '**/api/v2/auth/login').as('login');

        UserUtils.submitLogin(user.email, user.password);
        cy.wait('@login').its('response.statusCode').should('eq', 401);
        UserBtns.loginError().should('be.visible');

        UserUtils.submitLogin(user.email, newPassword);
        cy.wait('@login').its('response.statusCode').should('eq', 200);
        UserBtns.accountMenuBtn().click();
        cy.contains('[role="menu"]', user.name).should('be.visible');
    });
});
