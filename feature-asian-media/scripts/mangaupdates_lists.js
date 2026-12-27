// Zbiera wszystkie serie z list na MangaUpdates, razem z typem, przez API strony.
//
// Uruchomienie: będąc zalogowanym otwórz dowolną stronę www.mangaupdates.com i wklej całość w konsolę
// DevTools. Trwa to kilka minut, a na końcu pobierze się JSON dla import_mangaupdates_lists.sql - przenieś
// go na dysk D:. Karta musi zostać otwarta; po przerwaniu zaczyna się od nowa.
//
// Strona wystawia API pod własnym adresem (/api/v1) i uwierzytelnia je ciasteczkiem, więc skrypt nie
// potrzebuje ani hasła, ani tokena. Tylko czyta.
//
// Lista oddaje do 500 serii na stronę, ale bez typu i kategorii. Te ma wyszukiwarka serii, która umie
// filtrować po liście, typie i kategorii, więc pytamy ją osobno o każdy typ i kategorię. Oddaje do 100
// serii na stronę i najwyżej 10 000 na zapytanie. Doujinshi, artbooków i komiksów spoza Azji Wschodniej
// nie zwraca wcale - o wszystko, co po wyszukiwaniu nie ma typu, pytamy pojedynczo.
//
// Regulamin API pozwala na około 2 wyszukiwania na sekundę; idziemy po jednym zapytaniu na sekundę.

(async () => {
    const TYPES = ['Manga', 'Manhwa', 'Manhua', 'Novel'];
    const CATEGORIES = ['Webtoon/Webcomic', 'Black and White Webtoon/Webcomic', 'Full Color', 'Long Strip'];
    const LIST_PAGE_SIZE = 500;
    const SEARCH_PAGE_SIZE = 100;
    const SEARCH_LIMIT = 10000;
    const MAX_ATTEMPTS = 6;
    const DELAY_MS = 1000;

    const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

    async function api(path, body) {
        for (let attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            const response = await fetch(`/api/v1${path}`, body && {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify(body)
            });
            await sleep(DELAY_MS);
            if (response.ok) return response.json();
            if (response.status !== 429 && response.status < 500) {
                throw new Error(`${path} ${JSON.stringify(body)}: HTTP ${response.status}`);
            }
            const wait = Number(response.headers.get('Retry-After')) || 10;
            console.warn(`${path}: HTTP ${response.status}, czekam ${wait} s`);
            await sleep(wait * 1000);
        }
        throw new Error(`${path}: ${MAX_ATTEMPTS} nieudanych prób`);
    }

    async function allPages(path, query, pageSize) {
        const results = [];
        for (let page = 1; ; page++) {
            const response = await api(path, {...query, page, perpage: pageSize});
            if (path === '/series/search' && response.total_hits >= SEARCH_LIMIT) {
                throw new Error(`${JSON.stringify(query)}: ponad ${SEARCH_LIMIT} wyników, trzeba podzielić zapytanie`);
            }
            results.push(...response.results);
            if (!response.results.length || results.length >= response.total_hits) return results;
        }
    }

    const lists = await api('/lists');
    const series = new Map();
    for (const list of lists) {
        const items = await allPages(`/lists/${list.list_id}/search`, {}, LIST_PAGE_SIZE);
        for (const {record} of items) {
            series.set(record.series.id, {
                // Ten sam identyfikator co w adresie strony serii, w base36 - pod takim zapisuje go wtyczka.
                id: record.series.url.match(/\/series\/([0-9a-z]+)/)[1],
                title: record.series.title,
                list: list.list_id,
                type: null,
                categories: []
            });
        }
        console.log(`${list.title}: ${items.length}`);
        if (!items.length) continue;

        const onList = {list: String(list.list_id), orderby: 'title'};
        for (const type of TYPES) {
            for (const {record} of await allPages('/series/search', {...onList, type: [type]}, SEARCH_PAGE_SIZE)) {
                const known = series.get(record.series_id);
                if (known) known.type = record.type;
            }
        }
        for (const category of CATEGORIES) {
            for (const {record} of await allPages('/series/search', {...onList, category: [category]}, SEARCH_PAGE_SIZE)) {
                series.get(record.series_id)?.categories.push(category);
            }
        }
    }

    const untyped = [...series].filter(([, item]) => item.type === null);
    console.log(`Bez typu z wyszukiwarki: ${untyped.length}, pytam pojedynczo`);
    for (const [seriesId, item] of untyped) {
        const details = await api(`/series/${seriesId}`);
        item.type = details.type;
        item.categories = (details.categories ?? []).map(it => it.category).filter(it => CATEGORIES.includes(it));
    }

    const link = document.createElement('a');
    link.href = URL.createObjectURL(new Blob([JSON.stringify([...series.values()])], {type: 'application/json'}));
    link.download = 'mangaupdates-lists.json';
    link.click();
    console.log(`Gotowe: ${series.size} serii`);
})();
