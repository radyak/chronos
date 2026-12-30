package net.fvogel.chronos.wiki.service;

import net.fvogel.chronos.commons.exception.InvalidParameterException;
import net.fvogel.chronos.commons.exception.NotFoundException;
import net.fvogel.chronos.commons.lang.SupportedLanguage;
import net.fvogel.chronos.wiki.client.WikipediaApiClient;
import net.fvogel.chronos.wiki.config.caching.CachingConfig;
import net.fvogel.chronos.wiki.dto.WikipediaPageDto;
import net.fvogel.chronos.wiki.dto.WikipediaQueryDto;
import net.fvogel.chronos.wiki.dto.WikipediaQueryResultDto;
import net.fvogel.chronos.wiki.dto.getentities.WikipediaEntityDto;
import net.fvogel.chronos.wiki.dto.getentities.WikipediaEntityResultDto;
import net.fvogel.chronos.wiki.dto.getentities.WikipediaSiteLinkDto;
import net.fvogel.chronos.wiki.dto.search.WikipediaSearchResultDto;
import net.fvogel.chronos.wiki.mapper.WikipediaModelMapper;
import net.fvogel.chronos.wiki.model.WikipediaArticleInfo;
import net.fvogel.chronos.wiki.model.WikipediaArticleSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class WikipediaService {

    private static final Logger logger = LoggerFactory.getLogger(WikipediaService.class);

    /**
     * A Wikidata item id, e.g. {@code Q1234}.
     */
    private static final Pattern QID_PATTERN = Pattern.compile("^Q\\d+$");

    private final WikipediaApiClient apiClient;

    public WikipediaService(WikipediaApiClient apiClient) {
        this.apiClient = apiClient;
    }

    /**
     * Finds Wikipedia article infos (containing title, thumbnail, QID) by title (interpreted by language).
     *
     * @param title  The title or title part to search; must be at least 3 characters long
     * @param lang   (optional; default: "en") The language that the title is to be interpreted as & to search for
     * @param offset (optional) An offset, to start results at a later index (for pagination; wiki API returns 10 results by default)
     * @return A list of wikipedia articles
     */
    @Cacheable(CachingConfig.CACHE_NAME_WIKI_ARTICLES_SEARCH)
    public List<WikipediaArticleInfo> searchWikipediaArticlesByTitle(String title, SupportedLanguage lang, Integer offset) {
        logger.debug("Searching for title " + title + ", lang " + lang + ", offset " + offset);
        if (title == null || title.length() < 3) {
            throw new InvalidParameterException();
        }
        if (lang == null) {
            lang = SupportedLanguage.EN;
        }

        WikipediaSearchResultDto resultDto = this.apiClient.searchWikipediaArticleInfos(title, lang, offset);

        if (resultDto == null || resultDto.getQuery() == null || resultDto.getQuery().getPages() == null) {
            return Collections.emptyList();
        }
        return resultDto.getQuery().getPages().values().stream()
                .map(WikipediaModelMapper::mapToWikipediaShortResult)
                .toList();
    }

    /**
     * Loads a Wikipedia article
     *
     * @param qid
     * @param lang (optional; default: "en") The language that the title is to be interpreted as & to search for
     * @return The Wikipedia article
     */
    @Cacheable(CachingConfig.CACHE_NAME_WIKI_ARTICLE)
    public WikipediaArticleSummary findWikipediaSummaryByQid(String qid, SupportedLanguage lang) {
        logger.debug("Loading for ID " + qid + ", lang " + lang);
        if (qid == null || !QID_PATTERN.matcher(qid).matches()) {
            throw new InvalidParameterException();
        }
        if (lang == null) {
            lang = SupportedLanguage.EN;
        }
        String siteLinkKey = lang + "wiki";
        WikipediaEntityResultDto wikipediaEntityResultDto = this.apiClient.getEntityByQid(qid, lang);
        String title = Optional.ofNullable(wikipediaEntityResultDto)
                .map(WikipediaEntityResultDto::getEntities)
                .map(entities -> entities.get(qid))
                .map(WikipediaEntityDto::getSitelinks)
                .map(sitelinks -> sitelinks.get(siteLinkKey))
                .map(WikipediaSiteLinkDto::getTitle)
                .orElseThrow(NotFoundException::new);

        WikipediaQueryResultDto wikipediaQueryResultDto = this.apiClient.queryWikipediaArticleByTitle(title, lang);
        WikipediaPageDto page = Optional.ofNullable(wikipediaQueryResultDto)
                .map(WikipediaQueryResultDto::getQuery)
                .map(WikipediaQueryDto::getPages)
                .flatMap(pages -> pages.values().stream().findFirst())
                .orElseThrow(NotFoundException::new);

        return WikipediaModelMapper.mapToWikipediaSummary(page);
    }

}
