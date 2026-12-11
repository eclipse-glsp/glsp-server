/*******************************************************************************
 * Copyright (c) 2026 EclipseSource and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 ******************************************************************************/
package org.eclipse.glsp.server.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.glsp.server.di.ServerModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

public class GLSPConfiguratorTest {

   private final GLSPConfigurator configurator = new GLSPConfigurator(() -> null);

   @ParameterizedTest
   @CsvSource({
      "http://localhost:12345, true",
      "http://127.0.0.1:12345, true",
      "http://localhost, true",
      "http://127.0.0.1, true",
      "https://localhost:8443, true",
      "'http://[::1]:12345', true",
      "http://LOCALHOST:12345, true",
      "HTTP://LOCALHOST:12345, true",
      "https://example.com, false",
      "http://localhost.example.com, false",
      "http://localhost.example.com:12345, false",
      "http://127.0.0.1.nip.io:12345, false",
      "http://evil.example/http://localhost:1, false",
      "file://localhost, false",
      "vscode-webview://abc, false",
      "null, false",
      "'', false",
      "not a uri, false"
   })
   void checkOrigin(final String origin, final boolean expected) {
      assertEquals(expected, configurator.checkOrigin(origin), origin);
   }

   @Test
   void checkOriginAcceptsMissingHeader() {
      assertTrue(configurator.checkOrigin(null));
   }

   @ParameterizedTest
   @CsvSource({
      "https://glsp.example.com, true",
      "HTTPS://GLSP.example.com, true",
      "http://localhost:12345, true",
      "http://glsp.example.com, false",
      "https://glsp.example.com:8443, false",
      "https://other.example.com, false"
   })
   void checkOriginAcceptsAllowedOrigins(final String origin, final boolean expected) {
      GLSPConfigurator withAllowedOrigins = new GLSPConfigurator(() -> null, List.of("https://GLSP.example.com"));
      assertEquals(expected, withAllowedOrigins.checkOrigin(origin), origin);
   }

   @ParameterizedTest
   @CsvSource({
      "https://GLSP.example.com/, https://glsp.example.com",
      "https://glsp.example.com:443, https://glsp.example.com",
      "http://glsp.example.com:80, http://glsp.example.com",
      "http://glsp.example.com:8080, http://glsp.example.com:8080",
      "' https://glsp.example.com ', https://glsp.example.com"
   })
   void normalizesAllowedOrigins(final String origin, final String expected) {
      assertEquals(expected, GLSPConfigurator.normalizeOrigin(origin));
   }

   @ParameterizedTest
   @ValueSource(strings = { "null", "", "glsp.example.com", "file:///tmp/a.html", "vscode-webview://abc", "not a uri" })
   void rejectsInvalidAllowedOrigins(final String origin) {
      assertThrows(IllegalArgumentException.class, () -> new GLSPConfigurator(() -> null, List.of(origin)));
   }

   @Test
   void launcherPassesAllowedOriginsToItsConfigurator() {
      WebsocketServerLauncher launcher = new WebsocketServerLauncher(new ServerModule(), "glsp")
         .setAllowedOrigins(List.of("https://glsp.example.com:443/"));
      GLSPConfigurator launcherConfigurator = launcher.createConfigurator();

      assertTrue(launcherConfigurator.checkOrigin("https://glsp.example.com"));
      assertFalse(launcherConfigurator.checkOrigin("https://other.example.com"));
   }
}
