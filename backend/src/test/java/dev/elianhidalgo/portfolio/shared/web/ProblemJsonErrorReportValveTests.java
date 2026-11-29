package dev.elianhidalgo.portfolio.shared.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.junit.jupiter.api.Test;

class ProblemJsonErrorReportValveTests {

    private final ProblemJsonErrorReportValve valve = new ProblemJsonErrorReportValve();

    @Test
    void skipsWhenTheErrorWasAlreadyReported() throws Exception {
        Response response = mock(Response.class);
        when(response.isErrorReportRequired()).thenReturn(false);
        when(response.getStatus()).thenReturn(400);

        valve.report(mock(Request.class), response, null);

        verify(response, never()).getReporter();
        verify(response, never()).finishResponse();
    }

    @Test
    void writesTheProblemAndMarksTheErrorReported() throws Exception {
        Response response = mock(Response.class);
        StringWriter body = new StringWriter();
        when(response.isErrorReportRequired()).thenReturn(true);
        when(response.getStatus()).thenReturn(400);
        when(response.getReporter()).thenReturn(new PrintWriter(body));

        valve.report(mock(Request.class), response, null);

        org.assertj.core.api.Assertions.assertThat(body.toString())
                .isEqualTo("{\"type\":\"about:blank\",\"title\":\"Bad Request\",\"status\":400}");
        verify(response).setErrorReported();
        verify(response).finishResponse();
    }
}
