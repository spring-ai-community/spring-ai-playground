/*
 * Copyright © 2025 Jemin Huh (hjm1980@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springaicommunity.playground.service.tool.runtime;

import org.junit.jupiter.api.Test;
import org.springaicommunity.playground.service.tool.runtime.DefaultToolSpecFixtures.FetchStub;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NetworkResearchToolsTest extends FetchedToolResultTestSupport {

    private static final String OPENALEX_WORKS = """
            {"meta":{"count":220044},"results":[{"id":"https://openalex.org/W4410705984",
             "doi":"https://doi.org/10.18653/2026.findings-aacl.151","display_name":"Corrective Retrieval Augmented Generation",
             "publication_year":2026,"type":"article","cited_by_count":726,
             "authorships":[{"author":{"display_name":"Shi-Qi Yan"}},{"author":{"display_name":"Jia-Chen Gu"}}],
             "primary_location":{"source":{"display_name":"Findings of AACL"}},
             "open_access":{"is_oa":true,"oa_url":"https://arxiv.org/pdf/2401.15884"},
             "abstract_inverted_index":{"Large":[0],"language":[1],"models":[2],"hallucinate.":[3]}}]}
            """;

    static final String OPENALEX_AUTHOR = """
            {"id":"https://openalex.org/A5086198262","orcid":"https://orcid.org/0000-0002-9322-3515",
             "display_name":"Yoshua Bengio","works_count":1485,"cited_by_count":610290,
             "summary_stats":{"h_index":217,"i10_index":831},
             "last_known_institutions":[{"display_name":"Mila - Quebec Artificial Intelligence Institute","country_code":"CA"}],
             "topics":[{"display_name":"Neural Networks and Applications"}],
             "counts_by_year":[{"year":2024,"works_count":80,"cited_by_count":90000},
                               {"year":2026,"works_count":40,"cited_by_count":70000},
                               {"year":2025,"works_count":70,"cited_by_count":95000}]}
            """;

    private static final String CROSSREF_WORK = """
            {"status":"ok","message-type":"work","message":{"DOI":"10.1038/nature14539","title":["Deep learning"],
             "container-title":["Nature"],"publisher":"Springer Science and Business Media LLC","type":"journal-article",
             "published":{"date-parts":[[2015,5,27]]},"author":[{"given":"Yann","family":"LeCun"},{"given":"Yoshua","family":"Bengio"}],
             "volume":"521","issue":"7553","page":"436-444","is-referenced-by-count":79446,"references-count":103,
             "ISSN":["0028-0836"],"subject":[],"license":[{"URL":"https://www.springer.com/tdm"}],
             "URL":"https://doi.org/10.1038/nature14539","abstract":"<jats:p>Deep learning allows <jats:italic>models</jats:italic> to learn.</jats:p>"}}
            """;

    private static final String CROSSREF_LIST = """
            {"status":"ok","message":{"total-results":3232176,"items":[{"DOI":"10.4135/9781506368603.n2",
             "title":["What's Deep About Deep Learning?"],"issued":{"date-parts":[[2018]]},"container-title":["Deep Learning"],
             "type":"book-chapter","is-referenced-by-count":0,"publisher":"Corwin","URL":"https://doi.org/10.4135/9781506368603.n2"}]}}
            """;

    private static final String S2_CITATIONS = """
            {"offset":0,"next":1,"data":[{"isInfluential":false,"citingPaper":{"paperId":"bb5580df",
             "externalIds":{"DOI":"10.1016/j.ipm.2026.105279"},"url":"https://www.semanticscholar.org/paper/bb5580df",
             "title":"LexRevise-MT","year":2027,"venue":"IPM","citationCount":0,"authors":[{"name":"Carlos-Miguel Lorenzo"}]}}]}
            """;

    private static final String PUBMED_SEARCH = """
            {"esearchresult":{"count":"508","retmax":"2","idlist":["33283989","37646679"]}}
            """;

    private static final String PUBMED_SUMMARY = """
            {"result":{"uids":["33283989","37646679"],
             "33283989":{"uid":"33283989","pubdate":"2021 Jan 21","source":"N Engl J Med",
               "fulljournalname":"The New England journal of medicine",
               "title":"CRISPR-Cas9 Gene Editing for Sickle Cell Disease and β-Thalassemia.",
               "authors":[{"name":"Frangoul H"},{"name":"Altshuler D"},{"name":"Cappellini MD"},{"name":"Chen YS"},
                          {"name":"Domm J"},{"name":"Eustace BK"},{"name":"Foell J"}],
               "articleids":[{"idtype":"pubmed","value":"33283989"},{"idtype":"doi","value":"10.1056/NEJMoa2031054"}],
               "pubtype":["Clinical Trial","Journal Article"]},
             "37646679":{"uid":"37646679","error":"cannot get document summary"}}}
            """;

    static final String PUBMED_ARTICLE = """
            <?xml version="1.0" ?>
            <!DOCTYPE PubmedArticleSet PUBLIC "-//NLM//DTD PubMedArticle, 1st January 2025//EN" "https://dtd.nlm.nih.gov/ncbi/pubmed/out/pubmed_250101.dtd">
            <PubmedArticleSet><PubmedArticle><MedlineCitation Status="MEDLINE"><PMID Version="1">33283989</PMID>
            <Article><Journal><JournalIssue><PubDate><Year>2021</Year><Month>Jan</Month><Day>21</Day></PubDate></JournalIssue>
            <Title>The New England journal of medicine</Title></Journal>
            <ArticleTitle>CRISPR-Cas9 Gene Editing for Sickle Cell Disease and &#x3b2;-Thalassemia.</ArticleTitle>
            <Abstract><AbstractText Label="BACKGROUND">Editing <i>BCL11A</i> raises fetal hemoglobin.</AbstractText>
            <AbstractText Label="RESULTS">Both patients became transfusion independent.</AbstractText></Abstract>
            <AuthorList><Author><LastName>Frangoul</LastName><ForeName>Haydar</ForeName></Author>
            <Author><CollectiveName>CLIMB Investigators</CollectiveName></Author></AuthorList></Article>
            <MeshHeadingList><MeshHeading><DescriptorName UI="D000755">Anemia, Sickle Cell</DescriptorName></MeshHeading></MeshHeadingList>
            <KeywordList><Keyword>CRISPR</Keyword></KeywordList></MedlineCitation>
            <PubmedData><ArticleIdList><ArticleId IdType="pubmed">33283989</ArticleId><ArticleId IdType="doi">10.1056/NEJMoa2031054</ArticleId></ArticleIdList></PubmedData>
            </PubmedArticle></PubmedArticleSet>
            """;

    static final String TRIALS = """
            {"totalCount":1225,"studies":[{"protocolSection":{
             "identificationModule":{"nctId":"NCT05572294","briefTitle":"Mindfulness and Yoga Therapy for Acute Pain in Sickle Cell Disease"},
             "statusModule":{"overallStatus":"RECRUITING","startDateStruct":{"date":"2022-11-10"},"primaryCompletionDateStruct":{"date":"2023-02-02"}},
             "sponsorCollaboratorsModule":{"leadSponsor":{"name":"University of Texas Southwestern Medical Center"}},
             "conditionsModule":{"conditions":["Sickle Cell Disease"]},
             "designModule":{"studyType":"INTERVENTIONAL","phases":["NA"],"enrollmentInfo":{"count":39}},
             "armsInterventionsModule":{"interventions":[{"name":"Yoga therapy"}]},
             "contactsLocationsModule":{"locations":[{"country":"United States"},{"country":"United States"}]}}}],
             "nextPageToken":"ZVNj7o2E"}
            """;

    static final String DRUG_LABEL = """
            {"meta":{"results":{"skip":0,"limit":1,"total":1184}},"results":[{"effective_time":"20260429",
             "set_id":"00653b7c-7099-487e-9a01-e89781c21323","purpose":["Purpose Pain reliever/fever reducer"],
             "indications_and_usage":["Uses temporarily relieves minor aches and pains"],
             "warnings":["Warnings Allergy alert: Ibuprofen may cause a severe allergic reaction"],
             "openfda":{"brand_name":["Advil"],"generic_name":["IBUPROFEN"],"manufacturer_name":["Haleon US Holdings LLC"],
                        "route":["ORAL"],"product_type":["HUMAN OTC DRUG"]}}]}
            """;

    private static final String ADVERSE_EVENTS = """
            {"meta":{"last_updated":"2026-10-28"},"results":[{"term":"DRUG INEFFECTIVE","count":27693},{"term":"PAIN","count":19680}]}
            """;

    @Test
    void searchScholarlyWorksBuildsFilteredQueryAndRebuildsAbstract() {
        Map<String, Object> args = args("query", "retrieval augmented generation", "maxResults", 3L,
                "fromYear", 2020L, "openAccessOnly", true, "sort", "cited");
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchScholarlyWorks", args, FetchStub.create().json(
                "^https://api\\.openalex\\.org/works\\?search=retrieval\\+augmented\\+generation&per_page=3&select=id%2Cdoi%2C[^&]+"
                        + "&filter=from_publication_date%3A2020-01-01%2Cis_oa%3Atrue&sort=cited_by_count%3Adesc$",
                OPENALEX_WORKS)));

        assertThat(result.get("total")).isEqualTo(220044);
        Map<?, ?> work = first(result.get("results"));
        assertThat(work.get("title")).isEqualTo("Corrective Retrieval Augmented Generation");
        assertThat(work.get("authors")).isEqualTo(List.of("Shi-Qi Yan", "Jia-Chen Gu"));
        assertThat(work.get("venue")).isEqualTo("Findings of AACL");
        assertThat(work.get("isOpenAccess")).isEqualTo(true);
        assertThat(work.get("abstract")).isEqualTo("Large language models hallucinate.");
    }

    @Test
    void searchScholarlyWorksReportsHttpErrorsAndRejectsBadSort() {
        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchScholarlyWorks", args("query", "rag"),
                FetchStub.create().status("openalex", 429, "{\"error\":\"budget exceeded\"}")));
        assertThat(failure.get("success")).isEqualTo(false);
        assertThat(failure.get("status")).isEqualTo(429);

        fails(DefaultToolSpecFixtures.runWithFetch("searchScholarlyWorks", args("query", "rag", "sort", "popular"),
                FetchStub.create()), "sort must be one of");
        fails(DefaultToolSpecFixtures.runWithFetch("searchScholarlyWorks", args("query", "rag", "maxResults", 99L),
                FetchStub.create()), "maxResults must be an integer between 1 and 25");
    }

    @Test
    void getAuthorProfileResolvesOrcidDirectly() {
        Map<?, ?> profile = ok(DefaultToolSpecFixtures.runWithFetch("getAuthorProfile",
                args("author", "https://orcid.org/0000-0002-9322-3515"),
                FetchStub.create().json("^https://api\\.openalex\\.org/authors/orcid:0000-0002-9322-3515$", OPENALEX_AUTHOR)));

        assertThat(profile.get("name")).isEqualTo("Yoshua Bengio");
        assertThat(profile.get("hIndex")).isEqualTo(217);
        assertThat(profile.get("institutions")).isEqualTo(List.of(
                Map.of("name", "Mila - Quebec Artificial Intelligence Institute", "country", "CA")));
        assertThat(profile.get("topTopics")).isEqualTo(List.of("Neural Networks and Applications"));
        Map<?, ?> latestYear = first(profile.get("recentYears"));
        assertThat(latestYear.get("year")).isEqualTo(2026);
        assertThat(profile.containsKey("otherMatches")).isFalse();
    }

    @Test
    void getAuthorProfileSearchesByNameAndListsOtherMatches() {
        String candidates = "{\"results\":[" + OPENALEX_AUTHOR + ",{\"id\":\"https://openalex.org/A1\",\"display_name\":\"Y. Bengio\","
                + "\"works_count\":3,\"last_known_institutions\":[{\"display_name\":\"Université de Montréal\"}]}]}";
        Map<?, ?> profile = ok(DefaultToolSpecFixtures.runWithFetch("getAuthorProfile", args("author", "Yoshua Bengio"),
                FetchStub.create().json("^https://api\\.openalex\\.org/authors\\?search=Yoshua\\+Bengio&per_page=5$", candidates)));

        assertThat(profile.get("id")).isEqualTo("https://openalex.org/A5086198262");
        Map<?, ?> other = first(profile.get("otherMatches"));
        assertThat(other.get("name")).isEqualTo("Y. Bengio");
        assertThat(other.get("institution")).isEqualTo("Université de Montréal");
    }

    @Test
    void getAuthorProfileHandlesMissingAuthorAndEmptyInput() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("getAuthorProfile", args("author", "A999"),
                FetchStub.create().status("^https://api\\.openalex\\.org/authors/A999$", 404, "{}")));
        assertThat(missing.get("found")).isEqualTo(false);

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("getAuthorProfile", args("author", "Nobody"),
                FetchStub.create().status("openalex", 503, "unavailable")));
        assertThat(failure.get("success")).isEqualTo(false);

        fails(DefaultToolSpecFixtures.runWithFetch("getAuthorProfile", args("author", " "), FetchStub.create()),
                "author is required");
    }

    @Test
    void resolveDoiNormalizesUrlFormAndFlattensMetadata() {
        Map<?, ?> work = ok(DefaultToolSpecFixtures.runWithFetch("resolveDoi",
                args("doi", "https://doi.org/10.1038/nature14539"),
                FetchStub.create().json("^https://api\\.crossref\\.org/works/10\\.1038%2Fnature14539$", CROSSREF_WORK)));

        assertThat(work.get("title")).isEqualTo("Deep learning");
        assertThat(work.get("authors")).isEqualTo(List.of("Yann LeCun", "Yoshua Bengio"));
        assertThat(work.get("containerTitle")).isEqualTo("Nature");
        assertThat(work.get("published")).isEqualTo("2015-05-27");
        assertThat(work.get("citedByCount")).isEqualTo(79446);
        assertThat(work.get("license")).isEqualTo("https://www.springer.com/tdm");
        assertThat(work.get("abstract")).isEqualTo("Deep learning allows models to learn.");
    }

    @Test
    void resolveDoiReportsUnknownDoiAndRejectsMalformedInput() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("resolveDoi", args("doi", "doi:10.9999/nope"),
                FetchStub.create().status("^https://api\\.crossref\\.org/works/10\\.9999%2Fnope$", 404, "Resource not found.")));
        assertThat(missing).isEqualTo(Map.of("found", false, "doi", "10.9999/nope"));

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("resolveDoi", args("doi", "10.1038/nature14539"),
                FetchStub.create().status("crossref", 500, "error")));
        assertThat(failure.get("status")).isEqualTo(500);

        fails(DefaultToolSpecFixtures.runWithFetch("resolveDoi", args("doi", "nature14539"), FetchStub.create()),
                "doi must look like 10.1234/abc");
    }

    @Test
    void searchCrossrefSendsFiltersWithoutMailto() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchCrossref",
                args("query", "deep learning", "maxResults", 1L, "fromYear", 2015L, "workType", "book-chapter"),
                FetchStub.create().json("^https://api\\.crossref\\.org/works\\?query=deep\\+learning&rows=1&select=DOI%2Ctitle[^&]*"
                        + "&filter=from-pub-date%3A2015%2Ctype%3Abook-chapter$", CROSSREF_LIST)));

        assertThat(result.get("total")).isEqualTo(3232176);
        Map<?, ?> item = first(result.get("results"));
        assertThat(item.get("doi")).isEqualTo("10.4135/9781506368603.n2");
        assertThat(item.get("published")).isEqualTo("2018");
        assertThat(item.get("authors")).isEqualTo(List.of());
    }

    @Test
    void searchCrossrefReportsHttpErrorsAndRejectsBadType() {
        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchCrossref", args("query", "x"),
                FetchStub.create().status("crossref", 429, "slow down")));
        assertThat(failure.get("status")).isEqualTo(429);

        fails(DefaultToolSpecFixtures.runWithFetch("searchCrossref", args("query", "x", "workType", "Journal Article"),
                FetchStub.create()), "workType must be a Crossref type id");
    }

    @Test
    void getPaperCitationsPrefixesBareDoiAndKeepsSlashInPath() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("getPaperCitations",
                args("paperId", "10.1038/nature14539", "maxResults", 1L),
                FetchStub.create().json("^https://api\\.semanticscholar\\.org/graph/v1/paper/DOI:10\\.1038/nature14539/citations"
                        + "\\?fields=[^&]+&limit=1&offset=0$", S2_CITATIONS)));

        assertThat(result.get("paperId")).isEqualTo("DOI:10.1038/nature14539");
        assertThat(result.get("next")).isEqualTo(1);
        Map<?, ?> citation = first(result.get("citations"));
        assertThat(citation.get("title")).isEqualTo("LexRevise-MT");
        assertThat(citation.get("isInfluential")).isEqualTo(false);
        assertThat(citation.get("doi")).isEqualTo("10.1016/j.ipm.2026.105279");
    }

    @Test
    void getPaperCitationsHandlesUnknownPaperRateLimitAndBadId() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("getPaperCitations", args("paperId", "ARXIV:0000.00000"),
                FetchStub.create().status("ARXIV:0000\\.00000/citations", 404, "{\"error\":\"not found\"}")));
        assertThat(missing.get("found")).isEqualTo(false);

        Map<?, ?> limited = ok(DefaultToolSpecFixtures.runWithFetch("getPaperCitations", args("paperId", "CorpusId:215416146"),
                FetchStub.create().status("semanticscholar", 429, "{}")));
        assertThat(limited.get("status")).isEqualTo(429);

        fails(DefaultToolSpecFixtures.runWithFetch("getPaperCitations", args("paperId", "attention is all you need"),
                FetchStub.create()), "paperId must be");
    }

    @Test
    void searchPubMedChainsSearchAndSummaryAndSkipsErroredRecords() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchPubMed",
                args("query", "crispr sickle cell", "maxResults", 2L, "sort", "date"),
                FetchStub.create()
                        .json("^https://eutils\\.ncbi\\.nlm\\.nih\\.gov/entrez/eutils/esearch\\.fcgi\\?term=crispr\\+sickle\\+cell"
                                + "&retmax=2&sort=pub_date&db=pubmed&retmode=json&tool=spring-ai-playground$", PUBMED_SEARCH)
                        .json("^https://eutils\\.ncbi\\.nlm\\.nih\\.gov/entrez/eutils/esummary\\.fcgi\\?id=33283989%2C37646679"
                                + "&db=pubmed&retmode=json&tool=spring-ai-playground$", PUBMED_SUMMARY)));

        assertThat(result.get("total")).isEqualTo(508);
        List<?> records = (List<?>) result.get("results");
        assertThat(records).hasSize(1);
        Map<?, ?> record = (Map<?, ?>) records.getFirst();
        assertThat(record.get("doi")).isEqualTo("10.1056/NEJMoa2031054");
        assertThat(record.get("journal")).isEqualTo("The New England journal of medicine");
        assertThat((List<?>) record.get("authors")).hasSize(7).last().isEqualTo("et al.");
        assertThat(record.get("url")).isEqualTo("https://pubmed.ncbi.nlm.nih.gov/33283989/");
    }

    @Test
    void searchPubMedReturnsEmptyResultsWithoutSummaryCallAndReportsErrors() {
        Map<?, ?> empty = ok(DefaultToolSpecFixtures.runWithFetch("searchPubMed", args("query", "zzqqxx"),
                FetchStub.create().json("esearch\\.fcgi", "{\"esearchresult\":{\"count\":\"0\",\"idlist\":[]}}")));
        assertThat(empty.get("total")).isEqualTo(0);
        assertThat(empty.get("results")).isEqualTo(List.of());

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchPubMed", args("query", "crispr"),
                FetchStub.create().status("esearch", 429, "{\"error\":\"API rate limit exceeded\"}")));
        assertThat(failure.get("status")).isEqualTo(429);

        fails(DefaultToolSpecFixtures.runWithFetch("searchPubMed", args("query", "crispr", "sort", "citations"),
                FetchStub.create()), "sort must be one of: relevance, date");
    }

    @Test
    void getPubMedAbstractParsesXmlWithDoctypeAndInlineMarkup() {
        Map<?, ?> record = ok(DefaultToolSpecFixtures.runWithFetch("getPubMedAbstract", args("pmid", "33283989"),
                FetchStub.create().text("^https://eutils\\.ncbi\\.nlm\\.nih\\.gov/entrez/eutils/efetch\\.fcgi\\?db=pubmed&retmode=xml"
                        + "&tool=spring-ai-playground&id=33283989$", PUBMED_ARTICLE, "text/xml")));

        assertThat(record.get("title")).isEqualTo("CRISPR-Cas9 Gene Editing for Sickle Cell Disease and β-Thalassemia.");
        assertThat(record.get("journal")).isEqualTo("The New England journal of medicine");
        assertThat(record.get("pubDate")).isEqualTo("2021 Jan 21");
        assertThat(record.get("authors")).isEqualTo(List.of("Haydar Frangoul", "CLIMB Investigators"));
        assertThat(record.get("abstract")).isEqualTo(
                "BACKGROUND: Editing BCL11A raises fetal hemoglobin.\nRESULTS: Both patients became transfusion independent.");
        assertThat(record.get("doi")).isEqualTo("10.1056/NEJMoa2031054");
        assertThat(record.get("meshTerms")).isEqualTo(List.of("Anemia, Sickle Cell"));
        assertThat(record.get("keywords")).isEqualTo(List.of("CRISPR"));
    }

    @Test
    void getPubMedAbstractReportsMissingRecordAndRejectsNonNumericId() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("getPubMedAbstract", args("pmid", "999999999"),
                FetchStub.create().text("efetch", "<?xml version=\"1.0\" ?>\n<!DOCTYPE PubmedArticleSet PUBLIC \"x\" \"y\">\n"
                        + "<PubmedArticleSet></PubmedArticleSet>", "text/xml")));
        assertThat(missing).isEqualTo(Map.of("found", false, "pmid", "999999999"));

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("getPubMedAbstract", args("pmid", "33283989"),
                FetchStub.create().status("efetch", 502, "bad gateway")));
        assertThat(failure.get("status")).isEqualTo(502);

        fails(DefaultToolSpecFixtures.runWithFetch("getPubMedAbstract", args("pmid", "PMC123"), FetchStub.create()),
                "pmid must be a numeric PubMed id");
    }

    @Test
    void searchClinicalTrialsCombinesQueriesAndStatusFilter() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchClinicalTrials",
                args("condition", "sickle cell disease", "intervention", "yoga", "status", "recruiting, completed", "maxResults", 1L),
                FetchStub.create().json("^https://clinicaltrials\\.gov/api/v2/studies\\?query\\.cond=sickle\\+cell\\+disease"
                        + "&query\\.intr=yoga&filter\\.overallStatus=RECRUITING%2CCOMPLETED&pageSize=1&countTotal=true"
                        + "&format=json&fields=NCTId%2C[^&]+$", TRIALS)));

        assertThat(result.get("total")).isEqualTo(1225);
        assertThat(result.get("nextPageToken")).isEqualTo("ZVNj7o2E");
        Map<?, ?> study = first(result.get("studies"));
        assertThat(study.get("nctId")).isEqualTo("NCT05572294");
        assertThat(study.get("enrollment")).isEqualTo(39);
        assertThat(study.get("countries")).isEqualTo(List.of("United States"));
        assertThat(study.get("interventions")).isEqualTo(List.of("Yoga therapy"));
        assertThat(study.get("url")).isEqualTo("https://clinicaltrials.gov/study/NCT05572294");
    }

    @Test
    void searchClinicalTrialsRequiresACriterionAndKnownStatus() {
        fails(DefaultToolSpecFixtures.runWithFetch("searchClinicalTrials", args("status", "RECRUITING"), FetchStub.create()),
                "at least one of condition, intervention or term is required");
        fails(DefaultToolSpecFixtures.runWithFetch("searchClinicalTrials", args("condition", "asthma", "status", "OPEN"),
                FetchStub.create()), "unknown status OPEN");

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchClinicalTrials", args("term", "asthma"),
                FetchStub.create().status("clinicaltrials", 400, "Invalid value")));
        assertThat(failure.get("status")).isEqualTo(400);
    }

    @Test
    void getDrugLabelSearchesGenericOrBrandAndKeepsPresentSections() {
        Map<?, ?> label = ok(DefaultToolSpecFixtures.runWithFetch("getDrugLabel", args("drug", "Advil\""),
                FetchStub.create().json("^https://api\\.fda\\.gov/drug/label\\.json\\?limit=1&search=openfda\\.generic_name%3A%22Advil%22"
                        + "\\+openfda\\.brand_name%3A%22Advil%22$", DRUG_LABEL)));

        assertThat(label.get("brandName")).isEqualTo("Advil");
        assertThat(label.get("genericName")).isEqualTo("IBUPROFEN");
        assertThat(label.get("route")).isEqualTo(List.of("ORAL"));
        assertThat(label.get("matchingLabels")).isEqualTo(1184);
        Map<?, ?> sections = (Map<?, ?>) label.get("sections");
        assertThat(List.copyOf(sections.keySet())).isEqualTo(List.of("purpose", "indications", "warnings"));
        assertThat((String) label.get("disclaimer")).contains("not medical advice");
    }

    @Test
    void getDrugLabelReportsNoMatchAndRejectsEmptyName() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("getDrugLabel", args("drug", "zzqqq"),
                FetchStub.create().status("label\\.json", 404, "{\"error\":{\"code\":\"NOT_FOUND\"}}")));
        assertThat(missing).isEqualTo(Map.of("found", false, "drug", "zzqqq"));

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("getDrugLabel", args("drug", "ibuprofen"),
                FetchStub.create().status("label\\.json", 429, "{}")));
        assertThat(failure.get("status")).isEqualTo(429);

        fails(DefaultToolSpecFixtures.runWithFetch("getDrugLabel", args("drug", ""), FetchStub.create()), "drug is required");
    }

    @Test
    void searchDrugAdverseEventsCountsReactionsWithSeriousFilter() {
        Map<?, ?> result = ok(DefaultToolSpecFixtures.runWithFetch("searchDrugAdverseEvents",
                args("drug", "ibuprofen", "seriousOnly", true, "maxResults", 2L),
                FetchStub.create().json("^https://api\\.fda\\.gov/drug/event\\.json\\?search=\\(patient\\.drug\\.openfda\\.generic_name%3A%22ibuprofen%22"
                        + "\\+patient\\.drug\\.openfda\\.brand_name%3A%22ibuprofen%22\\)\\+AND\\+serious%3A1"
                        + "&count=patient\\.reaction\\.reactionmeddrapt\\.exact&limit=2$", ADVERSE_EVENTS)));

        assertThat(result.get("seriousOnly")).isEqualTo(true);
        assertThat(result.get("lastUpdated")).isEqualTo("2026-10-28");
        assertThat(result.get("reactions")).isEqualTo(List.of(
                Map.of("reaction", "DRUG INEFFECTIVE", "reports", 27693), Map.of("reaction", "PAIN", "reports", 19680)));
        assertThat((String) result.get("disclaimer")).contains("does not show that the drug caused");
    }

    @Test
    void searchDrugAdverseEventsHandlesNoReportsErrorsAndBadLimit() {
        Map<?, ?> missing = ok(DefaultToolSpecFixtures.runWithFetch("searchDrugAdverseEvents", args("drug", "zzqqq"),
                FetchStub.create().status("event\\.json", 404, "{}")));
        assertThat(missing.get("found")).isEqualTo(false);
        assertThat(missing.get("reactions")).isEqualTo(List.of());

        Map<?, ?> failure = ok(DefaultToolSpecFixtures.runWithFetch("searchDrugAdverseEvents", args("drug", "ibuprofen"),
                FetchStub.create().status("event\\.json", 500, "{}")));
        assertThat(failure.get("success")).isEqualTo(false);

        fails(DefaultToolSpecFixtures.runWithFetch("searchDrugAdverseEvents", args("drug", "ibuprofen", "maxResults", 0L),
                FetchStub.create()), "maxResults must be an integer between 1 and 50");
    }
}
