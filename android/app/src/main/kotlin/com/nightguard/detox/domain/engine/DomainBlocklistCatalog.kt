package com.nightguard.detox.domain.engine

/**
 * Built-in safe domains, category blocklists, and restricted keyword catalogs.
 */
internal object DomainBlocklistCatalog {

    val DEFAULT_SYSTEM_SAFE_DOMAINS = hashSetOf(
        "google.com", "google.co", "google.org",
        "duckduckgo.com", "bing.com", "yahoo.com", "yandex.com", "yandex.ru",
        "wikipedia.org", "wikimedia.org", "wiktionary.org",
        "github.com", "github.io", "gitlab.com", "bitbucket.org",
        "stackoverflow.com", "stackexchange.com",
        "android.com", "flutter.dev", "dart.dev", "kotlinlang.org",
        "microsoft.com", "apple.com", "support.google.com",
        "nightguard.app"
    )

    val SHOPPING_DOMAINS = hashSetOf(
        "amazon.com", "amazon.co.uk", "amazon.de", "amazon.fr", "amazon.eg", "amazon.sa",
        "ebay.com", "ebay.co.uk", "aliexpress.com", "alibaba.com", "walmart.com",
        "target.com", "shein.com", "temu.com", "etsy.com", "bestbuy.com",
        "shopify.com", "wish.com", "flipkart.com", "taobao.com", "jd.com",
        "newegg.com", "wayfair.com", "asos.com", "rakuten.com"
    )

    val DATING_DOMAINS = hashSetOf(
        "tinder.com", "bumble.com", "badoo.com", "hinge.co", "match.com",
        "okcupid.com", "pof.com", "ashleymadison.com", "adultfriendfinder.com",
        "zoosk.com", "grindr.com", "eharmony.com", "feeld.co", "pure.app",
        "happn.com", "seeking.com", "elitesingles.com"
    )

    val GAMING_DOMAINS = hashSetOf(
        "roblox.com", "steampowered.com", "steamcommunity.com", "epicgames.com",
        "twitch.tv", "ea.com", "ubisoft.com", "blizzard.com", "battle.net",
        "riotgames.com", "leagueoflegends.com", "ign.com", "crazygames.com",
        "poki.com", "minecraft.net", "playstation.com", "xbox.com", "nintendo.com"
    )

    val AI_TOOL_DOMAINS = hashSetOf(
        "chatgpt.com", "chat.openai.com", "claude.ai", "perplexity.ai",
        "midjourney.com", "character.ai", "poe.com", "deepseek.com",
        "cohere.com", "mistral.ai", "huggingface.co", "civitai.com"
    )

    val DEFAULT_RESTRICTED_KEYWORDS = listOf(
        "porn", "pornhub", "xxx", "hentai", "nsfw", "nude",
        "erotic", "fetish", "masturbate", "masturbation", "boobs",
        "incest", "onlyfans", "xhamster", "redtube", "youporn",
        "brazzers", "chaturbate", "livejasmin", "xvideos", "xnxx",
        "sex video", "sex tape", "strip club"
    )
}
