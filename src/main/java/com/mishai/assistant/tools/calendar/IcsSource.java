package com.mishai.assistant.tools.calendar;

import java.io.IOException;
import java.io.InputStream;

@FunctionalInterface
public interface IcsSource {
    InputStream open() throws IOException;
}