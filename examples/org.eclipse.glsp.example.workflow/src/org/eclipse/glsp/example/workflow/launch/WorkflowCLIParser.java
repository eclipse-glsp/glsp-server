/********************************************************************************
 * Copyright (c) 2020-2022 EclipseSource and others.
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
 ********************************************************************************/
package org.eclipse.glsp.example.workflow.launch;

import java.util.Arrays;
import java.util.List;

import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;
import org.apache.logging.log4j.Level;
import org.eclipse.glsp.server.launch.DefaultCLIParser;
import org.eclipse.glsp.server.websocket.GLSPConfigurator;

public class WorkflowCLIParser extends DefaultCLIParser {
   public static final String OPTION_WEBSOCKET = "websocket";
   public static final String OPTION_JETTY_LOG_LEVEL = "jettyLogLevel";
   public static final String OPTION_ALLOWED_ORIGINS = "allowedOrigins";

   public static final class WorkflowOptions {
      public static final Level WEBSOCKET_LOG_LEVEL = Level.INFO;
   }

   public WorkflowCLIParser(final String[] args, final String processName)
      throws ParseException {
      super(args, WorkflowCLIParser.getDefaultOptions(), processName);
   }

   public boolean isWebsocket() { return hasOption(OPTION_WEBSOCKET); }

   public Level parseWebsocketLogLevel() {
      String levelArg = parseOption(OPTION_JETTY_LOG_LEVEL, WorkflowOptions.WEBSOCKET_LOG_LEVEL.toString());
      return Level.toLevel(levelArg, WorkflowOptions.WEBSOCKET_LOG_LEVEL);
   }

   /** Parses comma-separated browser origins for the WebSocket launcher. */
   public List<String> parseAllowedOrigins() {
      String value = parseOption(OPTION_ALLOWED_ORIGINS, "");
      return value.isBlank() ? List.of()
         : Arrays.stream(value.split(",", -1)).map(GLSPConfigurator::normalizeOrigin).toList();
   }

   public static Options getDefaultOptions() {
      Options options = DefaultCLIParser.getDefaultOptions();
      options.addOption("w", OPTION_WEBSOCKET, false,
         "Use websocket launcher instead of default launcher.");
      options.addOption("j", OPTION_JETTY_LOG_LEVEL, true,
         "Set the log level for the Jetty websocket server. [default='INFO']");
      options.addOption("a", OPTION_ALLOWED_ORIGINS, true,
         "Comma-separated browser origins accepted in addition to loopback origins.");
      return options;
   }

}
