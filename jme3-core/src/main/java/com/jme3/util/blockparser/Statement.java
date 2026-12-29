/*
 * Copyright (c) 2009-2021 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.util.blockparser;

import java.util.ArrayList;
import java.util.List;

/**
 * Line of a block language, with the statements of the block it opens.
 */
public class Statement {

    /** Line number in the source. */
    protected int lineNumber;
    /** Text of the statement. */
    protected String line;
    /** Statements of the block the statement opens. */
    protected List<Statement> contents = new ArrayList<>();

    /**
     * Creates a statement.
     *
     * @param lineNumber line number in the source
     * @param line text of the statement
     */
    protected Statement(int lineNumber, String line) {
        this.lineNumber = lineNumber;
        this.line = line;
    }

    /**
     * Adds a statement to the block.
     *
     * @param statement statement to add
     */
    protected void addStatement(Statement statement) {
        contents.add(statement);
    }

    /**
     * Inserts a statement into the block.
     *
     * @param index index to insert at
     * @param statement statement to add
     */
    protected void addStatement(int index, Statement statement) {
        contents.add(index, statement);
    }

    /**
     * Returns the line number.
     *
     * @return line number
     */
    public int getLineNumber() {
        return lineNumber;
    }

    /**
     * Returns the line.
     *
     * @return line
     */
    public String getLine() {
        return line;
    }

    /**
     * Returns the contents.
     *
     * @return contents
     */
    public List<Statement> getContents() {
        return contents;
    }

    /**
     * Returns spaces for an indent.
     *
     * @param indent number of spaces
     * @return spaces
     */
    protected String getIndent(int indent) {
        return "                               ".substring(0, indent);
    }

    /**
     * Formats the statement and its block.
     *
     * @param indent number of spaces to indent by
     * @return formatted statement
     */
    protected String toString(int indent) {
        StringBuilder sb = new StringBuilder();
        sb.append(getIndent(indent));
        sb.append(line);
        if (contents != null) {
            sb.append(" {\n");
            for (Statement statement : contents) {
                sb.append(statement.toString(indent + 4));
                sb.append("\n");
            }
            sb.append(getIndent(indent));
            sb.append("}");
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return toString(0);
    }
}
