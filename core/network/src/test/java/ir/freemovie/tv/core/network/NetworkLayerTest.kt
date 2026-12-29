package ir.freemovie.tv.core.network

import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.directlinks.DirectCandidate
import ir.freemovie.tv.core.network.directlinks.DirectDetailResponse
import ir.freemovie.tv.core.network.directlinks.DirectLinkDto
import ir.freemovie.tv.core.network.directlinks.DirectLinksParser
import ir.freemovie.tv.core.network.directlinks.TitleMatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NetworkLayerTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun tmdbTrendingMoviesParsesCorrectly() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "page": 1,
                  "results": [
                    {
                      "id": 693134,
                      "title": "تلماسه: بخش دوم",
                      "original_title": "Dune: Part Two",
                      "release_date": "2024-02-27",
                      "poster_path": "/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg",
                      "backdrop_path": "/xOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg",
                      "overview": "ادامه داستان پاول",
                      "vote_average": 8.2
                    }
                  ],
                  "total_pages": 1
                }
                """.trimIndent(),
            ),
        )
        val api = NetworkFactory.tmdbApi(baseUrl = server.url("/").toString())
        val page = api.trendingMovies(apiKey = "test-key")
        val title = page.results.single().toDomain(TitleType.MOVIE)

        assertEquals(693134, title.tmdbId)
        assertEquals("تلماسه: بخش دوم", title.title)
        assertEquals("Dune: Part Two", title.titleEn)
        assertEquals(2024, title.year)
        assertEquals(8.2, title.rating ?: 0.0, 0.01)
    }

    @Test
    fun parserFiltersTrailersExtractsQualityAndFormatsSize() {
        val detail = DirectDetailResponse(
            title = "Dune Part Two",
            imdbid = "tt15239678",
            downloadLinks = listOf(
                DirectLinkDto(
                    label = "دانلود فیلم با کیفیت 1080p WEB-DL",
                    downloadUrl = "https://cdn.example.com/dune-1080.mp4",
                    fileSize = "1900",
                ),
                DirectLinkDto(
                    label = "تیزر فیلم",
                    downloadUrl = "https://cdn.example.com/teaser/dune.mp4",
                    fileSize = "40",
                ),
                DirectLinkDto(
                    label = "720p WEB-DL",
                    downloadUrl = "https://cdn.example.com/dune-720.mp4",
                    fileSize = "950",
                ),
            ),
        )

        val links = DirectLinksParser.extractMovieLinks(detail)
        assertEquals(2, links.size)
        assertEquals("1080p", links[0].quality)
        assertEquals("WEB DL", links[0].hint)
        assertEquals("1.86 GB", links[0].size)
        assertEquals("720p", links[1].quality)
        assertEquals("950 MB", links[1].size)
        assertNull(DirectLinksParser.formatSize("0"))
    }

    @Test
    fun matcherRanksAndVerifiesByImdbId() {
        val candidates = listOf(
            DirectCandidate(videosId = "1", title = "Dune", release = "1984"),
            DirectCandidate(videosId = "2", title = "Dune: Part Two", release = "2024"),
            DirectCandidate(videosId = "3", title = "Dune Part Two Extra", release = "2024"),
        )
        val ranked = TitleMatcher.rankCandidates(candidates, "Dune: Part Two", 2024)
        assertEquals("2", ranked.first().videosId)

        val match = DirectDetailResponse(title = "Anything", imdbid = "tt15239678")
        assertTrue(TitleMatcher.matchesDetail(match, "Dune: Part Two", 2024, "tt15239678"))
        assertFalse(TitleMatcher.matchesDetail(match, "Dune: Part Two", 2024, "tt00000000"))
    }

    @Test
    fun parserExtractsRealSeasonNumbersQualitiesAndEpisodeNumbers() {
        assertEquals("1080p", DirectLinksParser.extractQuality("کیفیت ۱۰۸۰ دوبله فارسی", null))
        assertEquals("2160p", DirectLinksParser.extractQuality("4K HDR", null))
        assertEquals("720p", DirectLinksParser.extractQuality("دوبله", "https://cdn.example.com/hp.720p.mp4"))
        assertEquals(2, DirectLinksParser.extractSeasonNumber("فصل دوم - 1080p", fallback = 1))
        assertEquals(3, DirectLinksParser.extractSeasonNumber("فصل ۳ دوبله", fallback = 1))
        assertEquals(4, DirectLinksParser.extractEpisodeNumber(order = 0, name = "قسمت ۴", url = null, fallback = 1))
    }
}
