/* Right Proper MCPatcher — Copyright (C) 2025 FalsePattern. All Rights Reserved.
 * Include this copyright and permission notice in all copies or substantial portions.
 * GNU Lesser General Public License, version 3 only; no warranty.
 * https://www.gnu.org/licenses/
 */
package com.falsepattern.mcpatcher.overlay;

import net.minecraft.client.resources.IResourceManager;
import java.io.IOException;

@FunctionalInterface
public interface ResourceGenerator {
    OverlayResourceManager.GeneratedResource gen(IResourceManager manager) throws IOException;
}
