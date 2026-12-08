# Insight

Upload a PensionsInfo XML report and a goal to receive professional-style
recommendations for reviewing the pension agreements in the report. The service
uses Spring AI with a local Ollama model and treats the uploaded XML as
read-only.

## Requirements

- Java 17 or newer
- Maven
- Ollama

Install Ollama on Windows from PowerShell:

```powershell
irm https://ollama.com/install.ps1 | iex
```

Download and start the configured model:

```sh
ollama run qwen2.5-coder:7b
```

By default, the application connects to Ollama at `http://localhost:11434`.
Override the endpoint or model with `OLLAMA_BASE_URL` and `OLLAMA_MODEL`.

## Run

```sh
mvn spring-boot:run
```

## Request suggestions

Send a UTF-8 XML file and a goal as multipart form data:

```sh
curl -X POST http://localhost:8080/api/pensions/suggestions \
  -F 'goal=Increase the monthly contribution to 5 percent' \
  -F 'file=@transaktion 110.xml;type=application/xml'
```

The response contains a concise review in the `suggestions` field; it does not
include or modify the XML. The service rejects invalid or unsafe XML input.
Uploads are limited to 5 MB.

Pension rules are configured in `src/main/resources/application.properties`.
The default rules encourage consideration of fees, contribution levels,
investment risk, guarantees, payout terms, and retirement timing where those
details are available, and require the agent to flag uncertainty rather than
invent facts. XML content and goals are sent to the configured Ollama endpoint.

To run the sample-file endpoint test without Ollama, run:

```sh
mvn -Dtest=PensionApplicationWithSampleXmlTest \
  -Dpension.test.xml="transaktion 110.xml" test
```

The test uses a stubbed model response. Provide the XML file separately; the
sample report is not included in the repository.
