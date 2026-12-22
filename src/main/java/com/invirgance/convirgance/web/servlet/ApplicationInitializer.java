package com.invirgance.convirgance.web.servlet;


import com.invirgance.convirgance.ConvirganceException;
import com.invirgance.convirgance.dbms.DBMS;
import com.invirgance.convirgance.dbms.Query;
import com.invirgance.convirgance.jdbc.datasource.DriverDataSource;
import com.invirgance.convirgance.jdbc.pool.ConnectionPool;
import com.invirgance.convirgance.jndi.util.RegisterDirectory;
import com.invirgance.convirgance.source.ClasspathSource;
import javax.sql.DataSource;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Properties;
import javax.naming.*;

/*
 * Copyright 2024 INVIRGANCE LLC

Permission is hereby granted, free of charge, to any person obtaining a copy 
of this software and associated documentation files (the “Software”), to deal 
in the Software without restriction, including without limitation the rights to 
use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies 
of the Software, and to permit persons to whom the Software is furnished to do 
so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all 
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED “AS IS”, WITHOUT WARRANTY OF ANY KIND, EXPRESS OR 
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, 
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE 
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER 
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, 
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE 
SOFTWARE.
 */

/**
 * Web application lifecycle listener that will load an <code>application.properties</code>
 * file if included in the project.
 *
 * @author jbanes
 */
public class ApplicationInitializer implements ServletContextListener
{
    private static final String OVERRIDE_PROPERTY = "convirgance.application.properties";
    private static HashMap<String,DataSource> jndiLookup = new HashMap<>();
    
    public static DataSource lookup(String path)
    {
        return jndiLookup.get(path);
    }
    
    private Properties getProperties()
    {
        Properties props = new Properties();
        String override = System.getProperty(OVERRIDE_PROPERTY);
        Path path;
        
        try
        {
            if(override != null && !override.trim().isEmpty())
            {
                path = Paths.get(override);
                
                if(!Files.isRegularFile(path)) throw new ConvirganceException("Properties file not found: " + path);
                
                props.load(Files.newInputStream(path));
            }
            else
            {
                props.load(new ClasspathSource("/application.properties").getInputStream());
            }
        }
        catch(IOException e) { throw new ConvirganceException(e); }
        
        return props;
    }
    
    private void setSystemProperties(Properties props)
    {
        for(var key : props.stringPropertyNames())
        {
            if(key.startsWith("jdbc.")) continue; // Do not record JDBC parameters
            if(System.getProperty(key) != null) continue; // Skip if the property is already set
            
            System.setProperty(key, props.getProperty(key));
        }
    }
    
    private int parseInt(Properties props, String key, int defaultValue)
    {
        String value = props.getProperty(key);
        
        if(value == null || value.isBlank()) return defaultValue;
        
        try
        {
            return Integer.parseInt(value);
        }
        catch(Throwable t)
        {
            System.err.println("INIT ERROR: Failed to parse value [" + value + "] for " + key + " as integer");
            
            return defaultValue;
        }
    }
    
    private String getWithDefault(Properties props, String key, String defaultValue)
    {
        String value = props.getProperty(key);
        
        if(value == null || value.isBlank()) return defaultValue;
        
        return defaultValue;
    }
    
    private DataSource getDataSource(Properties props, String name)
    {
        String url = props.getProperty("jdbc.database." + name + ".url");
        String username = props.getProperty("jdbc.database." + name + ".username", "");
        String password = props.getProperty("jdbc.database." + name + ".password", "");
        
        boolean pool = Boolean.parseBoolean(props.getProperty("jdbc.database." + name + ".pool"));
        int minimum = parseInt(props, "jdbc.database." + name + ".pool.minimum", 0);
        int maximum = parseInt(props, "jdbc.database." + name + ".pool,maximum", 10);
        int timeout = parseInt(props, "jdbc.database.pool." + name + ".timeout", 30000);
        
        boolean leak = Boolean.parseBoolean(props.getProperty("jdbc.database." + name + ".pool.leak"));
        int leakTimeout = parseInt(props, "jdbc.database.pool.leak.timeout", 5000);
        
        try
        {
            Class.forName("com.invirgance.convirgance.jdbc.datasource.DriverDataSource");
        }
        catch(Exception e)
        {
            throw new ConvirganceException("You must add convirgance-jdbc as a dependency to this project if you wish to use application.properties", e);
        }
        
        return getDataSource(url, username, password, pool, minimum, maximum, timeout, leak, leakTimeout);
    }
    
    private DataSource getDataSource(Properties props)
    {
        String url = props.getProperty("jdbc.database.url");
        String username = props.getProperty("jdbc.database.username", "");
        String password = props.getProperty("jdbc.database.password", "");
        
        boolean pool = Boolean.parseBoolean(props.getProperty("jdbc.database.pool"));
        int minimum = parseInt(props, "jdbc.database.pool.minimum", 0);
        int maximum = parseInt(props, "jdbc.database.pool.maximum", 10);
        int timeout = parseInt(props, "jdbc.database.pool.timeout", 30000);
        
        boolean leak = Boolean.parseBoolean(props.getProperty("jdbc.database.pool.leak"));
        int leakTimeout = parseInt(props, "jdbc.database.pool.leak.timeout", 5000);
        
        try
        {
            Class.forName("com.invirgance.convirgance.jdbc.datasource.DriverDataSource");
        }
        catch(Exception e)
        {
            throw new ConvirganceException("You must add convirgance-jdbc as a dependency to this project if you wish to use application.properties", e);
        }
        
        return getDataSource(url, username, password, pool, minimum, maximum, timeout, leak, leakTimeout);
    }

    private DataSource getDataSource(String url, String username, String password, boolean pool, int minimum, int maximum, int timeout, boolean leak, int leakTimeout)
    {
        var source = DriverDataSource.getDataSource(url, username, password);
        
        if(pool)
        {
            try
            {
                return ConnectionPool
                        .builder(source)
                        .minimum(minimum)
                        .maximum(maximum)
                        .connectionTimeout(Duration.ofMillis(timeout))
                        .leakDetection(leak)
                        .leakDetectionTimeout(Duration.ofMillis(leakTimeout))
                        .reclaimOnLeak(leak)
                        .build();
            }
            catch(SQLException e)
            {
                throw new ConvirganceException(e);
            }
        }
        
        return source;
    }
    
    private void registerDataSource(DataSource source, String path)
    {
        jndiLookup.put(path, source);

        try
        {   
            new InitialContext().rebind(path, source);
        }
        catch(NamingException naming) 
        {
            try
            {
                Class.forName("com.invirgance.convirgance.jndi.util.RegisterDirectory");
                
                registerDataSourceInitDirectory(source, path);
            }
            catch(Exception e)
            {
                System.out.println("Unable to bind to " + path + ". JNDI lookup will not be available...");
            }
        }
    }
    
    private void registerDataSourceInitDirectory(DataSource source, String path) throws NamingException
    {
        RegisterDirectory.register(path, source);
    }
    
    @Override
    public void contextInitialized(ServletContextEvent sce)
    {
        Properties props = getProperties();
        DataSource source = getDataSource(props);
        
        String key;
        String name;
        
        System.out.println("Intializing Convirgance Web Services Application...");
        
        setSystemProperties(props);
        
        if(props.containsKey("jdbc.database.jndi")) 
        {
            registerDataSource(source, props.getProperty("jdbc.database.jndi"));
        }

        if(props.containsKey("jdbc.init.sql.schema"))
        {
            System.out.println("Intializing database schema from file [" + props.getProperty("jdbc.init.sql.schema") + "]...");
            
            new DBMS(source).update(new Query(new ClasspathSource(props.getProperty("jdbc.init.sql.schema"))));
        }

        if(props.containsKey("jdbc.init.sql.data"))
        {
            System.out.println("Intializing database data from file [" + props.getProperty("jdbc.init.sql.data") + "]...");
            
            new DBMS(source).update(new Query(new ClasspathSource(props.getProperty("jdbc.init.sql.data"))));
        }
        
        for(var prop : props.keySet())
        {
            key = prop.toString();
            
            if(key.equals("jdbc.database.jndi")) continue;
            if(!key.startsWith("jdbc.database.")) continue;
            if(!key.endsWith(".jndi")) continue;

            name = key.substring("jdbc.database.".length(), key.lastIndexOf(".jndi"));
            source = getDataSource(props, name);

            if(props.containsKey(key)) 
            {
                registerDataSource(source, props.getProperty(key));
            }
        }
        
        System.out.println("Convirgance Web Services Application initialization complete");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce)
    {
    }
}
