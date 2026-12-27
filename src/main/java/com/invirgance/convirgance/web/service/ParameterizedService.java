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
package com.invirgance.convirgance.web.service;

import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.web.http.HttpRequest;
import com.invirgance.convirgance.web.parameter.MultiValueParameter;
import com.invirgance.convirgance.web.parameter.Parameter;
import com.invirgance.convirgance.web.servlet.ServiceState;
import java.util.List;

/**
 *
 * @author jbanes
 */
public abstract class ParameterizedService implements Service
{
    private List<Parameter> parameters;
    
    /**
     * Gets the list of parameters to extract from the request.
     *
     * @return The parameters list
     */
    public List<Parameter> getParameters()
    {
        return parameters;
    }
    
    /**
     * Sets the list of parameters to extract from the request.
     *
     * @param parameters The parameters list
     */
    public void setParameters(List<Parameter> parameters)
    {
        this.parameters = parameters;
    }
    
    protected JSONObject getParameters(HttpRequest request)
    {
        JSONObject parameters = new JSONObject();
        
        // Record the bindings to a thread local so it can be referenced deep in the heirarchy
        ServiceState.set("parameters", parameters);
        
        if(this.parameters == null) return parameters;
         
        for(Parameter parameter : this.parameters)
        {
            if(parameter instanceof MultiValueParameter) ((MultiValueParameter)parameter).getValues(request, parameters);
            else parameters.put(parameter.getName(), parameter.getValue(request));
        }
        
        return parameters;
    }
}
