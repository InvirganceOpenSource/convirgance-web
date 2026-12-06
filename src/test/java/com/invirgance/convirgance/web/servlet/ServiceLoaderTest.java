/*
 * The MIT License
 *
 * Copyright 2026 jbanes.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.invirgance.convirgance.web.servlet;

import com.invirgance.convirgance.test.servlet.TestHttpServletRequest;
import com.invirgance.convirgance.test.servlet.TestServletContext;
import com.invirgance.convirgance.web.service.SelectService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link ServiceLoader}, covering path resolution through
 * {@link TestServletContext}, context-path stripping, parent-path walk-up,
 * and descriptor caching. Each test uses its own loader instance so the
 * shared singleton's cache is never touched.
 *
 * @author jbanes
 */
public class ServiceLoaderTest
{
    @TempDir
    Path webappRoot;

    private static final String SELECT_SERVICE = """
        <?xml version="1.0" encoding="UTF-8"?>

        <SelectService>
            <binding>
                <ClasspathInputBinding>
                    <path>/data/customers.json</path>
                    <input>
                        <JSONInput />
                    </input>
                </ClasspathInputBinding>
            </binding>
            <output>
                <JSONOutput />
            </output>
        </SelectService>
        """;

    private TestServletContext context;
    private ServiceLoader loader;

    @BeforeEach
    public void setUp()
    {
        context = new TestServletContext();
        context.setRealPathRoot(webappRoot.toFile());

        loader = new ServiceLoader();
    }

    private TestHttpServletRequest request(String uri)
    {
        var request = new TestHttpServletRequest();

        request.setServletContext(context);
        request.setRequestURI(uri);

        return request;
    }

    @Test
    public void testLoadReturnsNullForMissingFile()
    {
        // No file exists at the resolved path, so load() returns null without
        // attempting to parse any XML.
        assertNull(loader.load(request("/missing-file"), "/missing-file"));
    }

    @Test
    public void testGetFindsServiceAtExactPath() throws Exception
    {
        Files.writeString(webappRoot.resolve("customers.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        var select = assertInstanceOf(SelectService.class, loader.get(request("/customers")));

        assertNotNull(select.getBinding());
        assertNotNull(select.getOutput());
    }

    @Test
    public void testGetStripsContextPath() throws Exception
    {
        Files.writeString(webappRoot.resolve("customers.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        var appRequest = request("/app/customers");

        appRequest.setContextPath("/app");

        // Without context-path stripping the loader would look for
        // /app/customers.xml and walk up to nothing; resolving at all proves
        // the prefix was removed.
        assertInstanceOf(SelectService.class, loader.get(appRequest));
    }

    @Test
    public void testGetFallsBackToParentPath() throws Exception
    {
        Files.writeString(webappRoot.resolve("customers.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        // /customers/123 and /customers/wiring.xml are both missing, so the
        // loader walks up from /customers/123 to /customers/ and finally to
        // /customers, where customers.xml resolves.
        assertInstanceOf(SelectService.class, loader.get(request("/customers/123")));
    }

    @Test
    public void testGetHandlesTrailingSlashAndXmlSuffix() throws Exception
    {
        // A trailing slash resolves to wiring.xml inside the directory.
        Path directory = Files.createDirectories(webappRoot.resolve("customers"));

        Files.writeString(directory.resolve("wiring.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        assertInstanceOf(SelectService.class, loader.get(request("/customers/")));

        // An explicit .xml suffix resolves to the file itself.
        Files.writeString(webappRoot.resolve("customers.xml"), SELECT_SERVICE, StandardCharsets.UTF_8);

        assertInstanceOf(SelectService.class, loader.get(request("/customers.xml")));
    }

    @Test
    public void testCacheServesRepeatedRequests() throws Exception
    {
        Path serviceFile = webappRoot.resolve("customers.xml");

        Files.writeString(serviceFile, SELECT_SERVICE, StandardCharsets.UTF_8);

        var first = assertInstanceOf(SelectService.class, loader.get(request("/customers")));

        Files.delete(serviceFile);

        // The deleted file's lastModified() is 0, so the cached descriptor
        // serves the already-parsed service without touching the file again.
        assertSame(first, loader.get(request("/customers")));
    }
}