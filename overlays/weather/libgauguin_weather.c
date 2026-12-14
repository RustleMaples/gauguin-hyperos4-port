/* Freestanding native ARM64 ELF patcher for com.miui.weather2. */
#include "weather_rules.h"

#define PT_LOAD      1u
#define PT_DYNAMIC   2u
#define PF_X         1u

#define DT_NULL      0
#define DT_PLTRELSZ  2
#define DT_HASH      4
#define DT_STRTAB    5
#define DT_SYMTAB    6
#define DT_RELA      7
#define DT_RELASZ    8
#define DT_RELAENT   9
#define DT_SYMENT    11
#define DT_PLTREL    20
#define DT_JMPREL    23
#define DT_GNU_HASH  0x6ffffef5

#define R_AARCH64_GLOB_DAT   1025u
#define R_AARCH64_JUMP_SLOT  1026u

#define AT_FDCWD     (-100)
#define O_RDONLY     0
#define O_CLOEXEC    02000000

#define PROT_READ    1
#define PROT_WRITE   2
#define PROT_EXEC    4

#define MAX_EXEC_SEGS 8
#define MAX_HITS      8

typedef struct {
    uint64_t r_offset;
    uint64_t r_info;
    int64_t  r_addend;
} Elf64_Rela_t;

typedef struct {
    uint8_t  e_ident[16];
    uint16_t e_type;
    uint16_t e_machine;
    uint32_t e_version;
    uint64_t e_entry;
    uint64_t e_phoff;
    uint64_t e_shoff;
    uint32_t e_flags;
    uint16_t e_ehsize;
    uint16_t e_phentsize;
    uint16_t e_phnum;
    uint16_t e_shentsize;
    uint16_t e_shnum;
    uint16_t e_shstrndx;
} Elf64_Ehdr_t;

typedef struct {
    uint32_t p_type;
    uint32_t p_flags;
    uint64_t p_offset;
    uint64_t p_vaddr;
    uint64_t p_paddr;
    uint64_t p_filesz;
    uint64_t p_memsz;
    uint64_t p_align;
} Elf64_Phdr_t;

typedef struct {
    int64_t  d_tag;
    uint64_t d_val;
} Elf64_Dyn_t;

typedef struct {
    uint32_t st_name;
    uint8_t  st_info;
    uint8_t  st_other;
    uint16_t st_shndx;
    uint64_t st_value;
    uint64_t st_size;
} Elf64_Sym_t;

typedef struct {
    uintptr_t start;
    uintptr_t end;
} exec_seg_t;

typedef struct {
    uintptr_t load_bias;
    uintptr_t max_vaddr;
    int       nexec;
    exec_seg_t exec[MAX_EXEC_SEGS];
    const uint8_t  *symtab;
    uint64_t        syment;
    const char     *strtab;
    const uint32_t *sysv_hash;
    const uint32_t *gnu_hash;
    const Elf64_Rela_t *rela;
    uint64_t            relasz;
    const Elf64_Rela_t *jmprel;
    uint64_t            pltrelsz;
} elf_info_t;

__attribute__((visibility("hidden")))
void *memset(void *dst, int c, unsigned long n) {
    uint8_t *d = (uint8_t *)dst;
    uint8_t v = (uint8_t)c;
    for (unsigned long i = 0; i < n; i++)
        d[i] = v;
    return dst;
}

__attribute__((visibility("hidden")))
void *memcpy(void *dst, const void *src, unsigned long n) {
    uint8_t *d = (uint8_t *)dst;
    const uint8_t *s = (const uint8_t *)src;
    for (unsigned long i = 0; i < n; i++)
        d[i] = s[i];
    return dst;
}

static int c_strcmp(const char *a, const char *b) {
    while (*a && *a == *b) {
        a++;
        b++;
    }
    return (int)(uint8_t)*a - (int)(uint8_t)*b;
}

static unsigned long c_strlen(const char *s) {
    unsigned long n = 0;
    while (s[n])
        n++;
    return n;
}

static inline long sys_mprotect(void *addr, unsigned long len, int prot) {
    register long x0 __asm__("x0") = (long)addr;
    register long x1 __asm__("x1") = (long)len;
    register long x2 __asm__("x2") = (long)prot;
    register long x8 __asm__("x8") = 226; /* __NR_mprotect on aarch64 */
    __asm__ volatile("svc #0" : "+r"(x0) : "r"(x1), "r"(x2), "r"(x8) : "memory");
    return x0;
}

static inline long sys_openat(int dirfd, const char *path, int flags) {
    register long x0 __asm__("x0") = (long)dirfd;
    register long x1 __asm__("x1") = (long)path;
    register long x2 __asm__("x2") = (long)flags;
    register long x3 __asm__("x3") = 0;
    register long x8 __asm__("x8") = 56; /* __NR_openat on aarch64 */
    __asm__ volatile("svc #0" : "+r"(x0) : "r"(x1), "r"(x2), "r"(x3), "r"(x8) : "memory");
    return x0;
}

static inline long sys_read(int fd, void *buf, unsigned long len) {
    register long x0 __asm__("x0") = (long)fd;
    register long x1 __asm__("x1") = (long)buf;
    register long x2 __asm__("x2") = (long)len;
    register long x8 __asm__("x8") = 63; /* __NR_read on aarch64 */
    __asm__ volatile("svc #0" : "+r"(x0) : "r"(x1), "r"(x2), "r"(x8) : "memory");
    return x0;
}

static inline long sys_close(int fd) {
    register long x0 __asm__("x0") = (long)fd;
    register long x8 __asm__("x8") = 57; /* __NR_close on aarch64 */
    __asm__ volatile("svc #0" : "+r"(x0) : "r"(x8) : "memory");
    return x0;
}

static inline long sys_getpid(void) {
    register long x0 __asm__("x0");
    register long x8 __asm__("x8") = 172; /* __NR_getpid on aarch64 */
    __asm__ volatile("svc #0" : "=r"(x0) : "r"(x8) : "memory");
    return x0;
}

static inline void flush_icache_word(uintptr_t addr) {
    __asm__ volatile(
        "dc cvau, %0\n\t"
        "dsb ish\n\t"
        "ic ivau, %0\n\t"
        "dsb ish\n\t"
        "isb"
        : : "r"(addr) : "memory");
}

static int write_insn(uint32_t *addr, uint32_t insn, uintptr_t page_size) {
    if (*addr == insn)
        return 1;
    uintptr_t page = (uintptr_t)addr & ~(page_size - 1u);
    /* Try RWX first to keep EXEC bit continuously set on CoW file pages. */
    if (sys_mprotect((void *)page, page_size, PROT_READ | PROT_WRITE | PROT_EXEC) < 0) {
        if (sys_mprotect((void *)page, page_size, PROT_READ | PROT_WRITE) < 0)
            return 0;
    }
    *addr = insn;
    flush_icache_word((uintptr_t)addr);
    sys_mprotect((void *)page, page_size, PROT_READ | PROT_EXEC);
    return 1;
}

static int addr_in_exec(const elf_info_t *ei, uintptr_t addr) {
    for (int i = 0; i < ei->nexec; i++) {
        if (addr >= ei->exec[i].start && addr + 8u <= ei->exec[i].end)
            return 1;
    }
    return 0;
}

static uintptr_t resolve_dyn_ptr(const elf_info_t *ei, uintptr_t elf_base, uint64_t val) {
    if (val == 0)
        return 0;
    if (val >= (uint64_t)elf_base && val < (uint64_t)ei->load_bias + ei->max_vaddr)
        return (uintptr_t)val;
    return ei->load_bias + (uintptr_t)val;
}

static int parse_elf(uintptr_t elf_base, uintptr_t page_size, elf_info_t *ei) {
    for (unsigned i = 0; i < sizeof(*ei); i++)
        ((uint8_t *)ei)[i] = 0;

    if (elf_base == 0 || (elf_base & 3u) != 0)
        return 0;
    const Elf64_Ehdr_t *eh = (const Elf64_Ehdr_t *)elf_base;
    if (eh->e_ident[0] != 0x7f || eh->e_ident[1] != 'E' ||
        eh->e_ident[2] != 'L'  || eh->e_ident[3] != 'F' ||
        eh->e_ident[4] != 2    || eh->e_machine != 183 ||
        eh->e_phentsize != sizeof(Elf64_Phdr_t) ||
        eh->e_phnum == 0 || eh->e_phnum > 64)
        return 0;

    const Elf64_Phdr_t *phdrs = (const Elf64_Phdr_t *)(elf_base + (uintptr_t)eh->e_phoff);
    uint64_t min_vaddr = ~(uint64_t)0;
    uint64_t max_vaddr = 0;
    const Elf64_Phdr_t *dyn_ph = 0;

    for (uint16_t i = 0; i < eh->e_phnum; i++) {
        if (phdrs[i].p_type == PT_LOAD) {
            uint64_t p_lo = phdrs[i].p_vaddr & ~(uint64_t)(page_size - 1u);
            uint64_t p_hi = phdrs[i].p_vaddr + phdrs[i].p_memsz;
            if (p_lo < min_vaddr)
                min_vaddr = p_lo;
            if (p_hi > max_vaddr)
                max_vaddr = p_hi;
        } else if (phdrs[i].p_type == PT_DYNAMIC) {
            dyn_ph = &phdrs[i];
        }
    }
    if (min_vaddr == ~(uint64_t)0 || max_vaddr <= min_vaddr)
        return 0;

    ei->load_bias = elf_base - (uintptr_t)min_vaddr;
    ei->max_vaddr = (uintptr_t)max_vaddr;

    for (uint16_t i = 0; i < eh->e_phnum; i++) {
        if (phdrs[i].p_type == PT_LOAD && (phdrs[i].p_flags & PF_X) != 0) {
            uint64_t len = phdrs[i].p_filesz < phdrs[i].p_memsz
                         ? phdrs[i].p_filesz : phdrs[i].p_memsz;
            uintptr_t s = (ei->load_bias + (uintptr_t)phdrs[i].p_vaddr + 3u) & ~(uintptr_t)3u;
            uintptr_t e = (ei->load_bias + (uintptr_t)(phdrs[i].p_vaddr + len)) & ~(uintptr_t)3u;
            if (e > s && ei->nexec < MAX_EXEC_SEGS) {
                ei->exec[ei->nexec].start = s;
                ei->exec[ei->nexec].end = e;
                ei->nexec++;
            }
        }
    }
    if (ei->nexec == 0)
        return 0;

    if (dyn_ph) {
        const Elf64_Dyn_t *dyn = (const Elf64_Dyn_t *)(ei->load_bias + (uintptr_t)dyn_ph->p_vaddr);
        uint64_t d_sym = 0, d_str = 0, d_hash = 0, d_ghash = 0;
        uint64_t d_rela = 0, d_relasz = 0, d_jmprel = 0, d_pltrelsz = 0;
        int64_t pltrel_type = DT_RELA;
        ei->syment = sizeof(Elf64_Sym_t);
        for (uint64_t i = 0; i < dyn_ph->p_memsz / sizeof(Elf64_Dyn_t); i++) {
            if (dyn[i].d_tag == DT_NULL)
                break;
            switch (dyn[i].d_tag) {
            case DT_SYMTAB:   d_sym = dyn[i].d_val; break;
            case DT_STRTAB:   d_str = dyn[i].d_val; break;
            case DT_SYMENT:   if (dyn[i].d_val >= sizeof(Elf64_Sym_t)) ei->syment = dyn[i].d_val; break;
            case DT_HASH:     d_hash = dyn[i].d_val; break;
            case DT_GNU_HASH: d_ghash = dyn[i].d_val; break;
            case DT_RELA:     d_rela = dyn[i].d_val; break;
            case DT_RELASZ:   d_relasz = dyn[i].d_val; break;
            case DT_JMPREL:   d_jmprel = dyn[i].d_val; break;
            case DT_PLTRELSZ: d_pltrelsz = dyn[i].d_val; break;
            case DT_PLTREL:   pltrel_type = (int64_t)dyn[i].d_val; break;
            default: break;
            }
        }
        ei->symtab    = (const uint8_t *)resolve_dyn_ptr(ei, elf_base, d_sym);
        ei->strtab    = (const char *)resolve_dyn_ptr(ei, elf_base, d_str);
        ei->sysv_hash = (const uint32_t *)resolve_dyn_ptr(ei, elf_base, d_hash);
        ei->gnu_hash  = (const uint32_t *)resolve_dyn_ptr(ei, elf_base, d_ghash);
        ei->rela      = (const Elf64_Rela_t *)resolve_dyn_ptr(ei, elf_base, d_rela);
        ei->relasz    = d_relasz;
        if (pltrel_type == DT_RELA) {
            ei->jmprel   = (const Elf64_Rela_t *)resolve_dyn_ptr(ei, elf_base, d_jmprel);
            ei->pltrelsz = d_pltrelsz;
        }
    }
    return 1;
}

static uint32_t gnu_hash_str(const char *s) {
    uint32_t h = 5381u;
    for (const uint8_t *p = (const uint8_t *)s; *p; p++)
        h = (h << 5) + h + *p;
    return h;
}

static uint32_t elf_hash_str(const char *s) {
    uint32_t h = 0;
    for (const uint8_t *p = (const uint8_t *)s; *p; p++) {
        h = (h << 4) + *p;
        uint32_t g = h & 0xf0000000u;
        if (g)
            h ^= g >> 24;
        h &= ~g;
    }
    return h;
}

static uintptr_t lookup_dynsym(const elf_info_t *ei, const char *name) {
    if (!ei->symtab || !ei->strtab)
        return 0;

    if (ei->gnu_hash) {
        const uint32_t *gh = ei->gnu_hash;
        uint32_t nbuckets = gh[0];
        uint32_t symoffset = gh[1];
        uint32_t bloom_size = gh[2];
        uint32_t bloom_shift = gh[3];
        if (nbuckets && bloom_size) {
            const uint64_t *bloom = (const uint64_t *)(gh + 4);
            const uint32_t *buckets = (const uint32_t *)(bloom + bloom_size);
            const uint32_t *chain = buckets + nbuckets;
            uint32_t h = gnu_hash_str(name);
            uint64_t word = bloom[(h / 64u) % bloom_size];
            uint64_t mask = (1ULL << (h & 63u)) | (1ULL << ((h >> bloom_shift) & 63u));
            if ((word & mask) != mask)
                return 0;
            uint32_t symidx = buckets[h % nbuckets];
            if (symidx < symoffset)
                return 0;
            for (;;) {
                const Elf64_Sym_t *sym = (const Elf64_Sym_t *)(ei->symtab + (uintptr_t)symidx * ei->syment);
                uint32_t ch = chain[symidx - symoffset];
                if ((ch | 1u) == (h | 1u) && c_strcmp(ei->strtab + sym->st_name, name) == 0) {
                    if (sym->st_shndx != 0 && sym->st_value != 0)
                        return ei->load_bias + (uintptr_t)sym->st_value;
                    return 0;
                }
                if (ch & 1u)
                    break;
                symidx++;
            }
            return 0;
        }
    }

    if (ei->sysv_hash) {
        const uint32_t *sh = ei->sysv_hash;
        uint32_t nbuckets = sh[0];
        uint32_t nchain = sh[1];
        if (nbuckets && nchain) {
            const uint32_t *buckets = sh + 2;
            const uint32_t *chains = buckets + nbuckets;
            uint32_t h = elf_hash_str(name);
            for (uint32_t idx = buckets[h % nbuckets]; idx != 0 && idx < nchain; idx = chains[idx]) {
                const Elf64_Sym_t *sym = (const Elf64_Sym_t *)(ei->symtab + (uintptr_t)idx * ei->syment);
                if (c_strcmp(ei->strtab + sym->st_name, name) == 0) {
                    if (sym->st_shndx != 0 && sym->st_value != 0)
                        return ei->load_bias + (uintptr_t)sym->st_value;
                    return 0;
                }
            }
        }
    }
    return 0;
}

static int check_call_anchors(const uint32_t *p, const uint8_t ca_idx[2],
                              const uint8_t ca_slot[2], const uintptr_t anchors[NUM_ANCHORS]) {
    for (int m = 0; m < 2; m++) {
        uint8_t slot = ca_slot[m];
        if (slot == 0)
            continue;
        if (slot > NUM_ANCHORS || anchors[slot - 1] == 0)
            return 0;
        const uint32_t *bl_pc = p + ca_idx[m];
        uint32_t insn = *bl_pc;
        if ((insn >> 26) != 0x25u)
            return 0;
        int32_t disp = ((int32_t)(insn << 6)) >> 6;
        uintptr_t target = (uintptr_t)bl_pc + (intptr_t)disp * 4;
        if (target != anchors[slot - 1])
            return 0;
    }
    return 1;
}

static int find_pattern_matches(const elf_info_t *ei, uint32_t len,
                                const uint32_t pat[MAX_PAT_LEN], const uint32_t msk[MAX_PAT_LEN],
                                const uint8_t ca_idx[2], const uint8_t ca_slot[2],
                                const uintptr_t anchors[NUM_ANCHORS],
                                int max_collect, uint32_t *hits_out[MAX_HITS]) {
    if (len == 0 || len > MAX_PAT_LEN)
        return 0;
    for (int m = 0; m < 2; m++) {
        if (ca_slot[m] != 0) {
            if (ca_slot[m] > NUM_ANCHORS || anchors[ca_slot[m] - 1] == 0)
                return 0;
        }
    }

    int count = 0;
    uint32_t m0 = msk[0], p0 = pat[0];
    for (int s = 0; s < ei->nexec; s++) {
        uintptr_t start = ei->exec[s].start;
        uintptr_t end = ei->exec[s].end;
        if (end < start || (end - start) < (uintptr_t)len * 4u)
            continue;
        const uint32_t *cur = (const uint32_t *)start;
        const uint32_t *last = (const uint32_t *)(end - (uintptr_t)len * 4u);
        for (; cur <= last; cur++) {
            if ((*cur & m0) != p0)
                continue;
            uint32_t j = 1;
            for (; j < len; j++) {
                if ((cur[j] & msk[j]) != pat[j])
                    break;
            }
            if (j != len)
                continue;
            if (ca_slot[0] || ca_slot[1]) {
                if (!check_call_anchors(cur, ca_idx, ca_slot, anchors))
                    continue;
            }
            if (count < max_collect)
                hits_out[count] = (uint32_t *)(uintptr_t)cur;
            count++;
            if (count > max_collect)
                return count;
        }
    }
    return count;
}

static int relax_pattern(const struct rule_def *r, int lvl,
                         uint32_t rpat[MAX_PAT_LEN], uint32_t rmsk[MAX_PAT_LEN]) {
    int changed = 0;
    uint32_t ldr_relax = (lvl == 1) ? 0xffc003ffu : 0xffc00000u;

    for (uint32_t j = 0; j < r->len; j++) {
        uint32_t m = r->msk[j];
        uint32_t p = r->pat[j];
        uint32_t nm = m;
        if (m == 0xffffffffu) {
            if ((p & 0x3b000000u) == 0x39000000u) {
                nm = ldr_relax;
            } else if ((p & 0xffc00000u) == 0x91400000u) {
                nm = 0xffc003ffu;
            } else if (lvl >= 2) {
                if ((p & 0x7f00001fu) == 0x7100001fu)
                    nm = 0xffc003ffu;
                else if ((p & 0x7f00001fu) == 0x6b00001fu)
                    nm = 0xffff801fu;
            }
        }
        if (nm != m)
            changed = 1;
        rmsk[j] = nm;
        rpat[j] = p & nm;
    }

    if (!changed)
        return 0;

    for (uint32_t k = 0; k < r->npatch && k < MAX_PATCHES; k++) {
        uint32_t off = r->patches[k].offset;
        if (off < r->len) {
            rpat[off] = r->pat[off];
            rmsk[off] = r->msk[off];
        }
    }
    return 1;
}

static int match_rule(const elf_info_t *ei, const struct rule_def *r,
                      const uintptr_t anchors[NUM_ANCHORS],
                      uint32_t *hits_out[MAX_HITS]) {
    static const uint8_t zero_ca[2] = { 0, 0 };
    uint32_t count = (uint32_t)find_pattern_matches(
        ei, r->len, r->pat, r->msk,
        (r->ca_slot[0] || r->ca_slot[1]) ? r->ca_idx : zero_ca,
        r->ca_slot, anchors, MAX_HITS, hits_out);
    if (count >= 1 && count <= MAX_HITS)
        return (int)count;

    uint32_t rpat[MAX_PAT_LEN], rmsk[MAX_PAT_LEN];
    for (int lvl = 1; lvl <= 2; lvl++) {
        if (!relax_pattern(r, lvl, rpat, rmsk))
            continue;
        int rhits = find_pattern_matches(
            ei, r->len, rpat, rmsk,
            r->ca_idx, r->ca_slot, anchors, 1, hits_out);
        if (rhits == 1)
            return 1;
    }
    return 0;
}

static void resolve_anchors(const elf_info_t *ei, uintptr_t anchors[NUM_ANCHORS]) {
    static const uint8_t zero_ca[2] = { 0, 0 };
    for (int i = 0; i < NUM_ANCHORS; i++) {
        anchors[i] = 0;
        const struct anchor_def *a = &ANCHORS[i];
        uint32_t *hit[MAX_HITS];
        int c = find_pattern_matches(ei, a->len, a->pat, a->msk, zero_ca, zero_ca, anchors, 1, hit);
        if (c == 1) {
            anchors[i] = (uintptr_t)hit[0];
            continue;
        }
        struct rule_def tmp;
        for (unsigned k = 0; k < sizeof(tmp); k++)
            ((uint8_t *)&tmp)[k] = 0;
        tmp.len = a->len;
        for (uint32_t j = 0; j < a->len; j++) {
            tmp.pat[j] = a->pat[j];
            tmp.msk[j] = a->msk[j];
        }
        uint32_t rpat[MAX_PAT_LEN], rmsk[MAX_PAT_LEN];
        for (int lvl = 1; lvl <= 2; lvl++) {
            if (!relax_pattern(&tmp, lvl, rpat, rmsk))
                continue;
            int rc = find_pattern_matches(ei, a->len, rpat, rmsk, zero_ca, zero_ca, anchors, 1, hit);
            if (rc == 1) {
                anchors[i] = (uintptr_t)hit[0];
                break;
            }
        }
    }
}

static int compute_patch_word(const struct patch_desc *p, const uint32_t *target,
                              int32_t city_limit, const uintptr_t anchors[NUM_ANCHORS],
                              uint32_t *out_word) {
    uint32_t arg = p->arg;
    switch (p->kind) {
    case 0:
        *out_word = arg;
        return 1;
    case 1:
        *out_word = (*target & 0xffc003ffu) | ((((uint32_t)city_limit * 2u) & 0xfffu) << 10);
        return 1;
    case 2:
        *out_word = *target ^ 1u;
        return 1;
    case 3:
        *out_word = 0x14000000u | (arg & 0x03ffffffu);
        return 1;
    case 4: {
        int32_t rel = (int32_t)arg;
        uint32_t w8 = target[rel];
        int32_t disp;
        if (((w8 | 0x80000000u) >> 26) == 0x25u) {
            disp = ((int32_t)(w8 << 6)) >> 6;
        } else if ((w8 & 0xff000010u) == 0x54000000u || ((w8 & 0x7e000000u) == 0x34000000u)) {
            disp = ((int32_t)((w8 >> 5) << 13)) >> 13;
        } else if ((w8 & 0x7e000000u) == 0x36000000u) {
            disp = ((int32_t)((w8 >> 5) << 18)) >> 18;
        } else {
            return 0;
        }
        *out_word = 0x14000000u | ((uint32_t)(disp + rel) & 0x03ffffffu);
        return 1;
    }
    case 5: {
        uint32_t w8 = *target;
        if (((w8 & 0x7f000000u) | 0x01000000u) == 0x37000000u) {
            *out_word = (w8 & ~(0x3fffu << 5)) | ((arg & 0x3fffu) << 5);
            return 1;
        }
        if ((w8 & 0xff000010u) == 0x54000000u) {
            *out_word = (w8 & 0x5400000fu) | ((arg & 0x7ffffu) << 5);
            return 1;
        }
        if (((w8 & 0x7f000000u) | 0x01000000u) == 0x35000000u) {
            *out_word = (w8 & ~(0x7ffffu << 5)) | ((arg & 0x7ffffu) << 5);
            return 1;
        }
        return 0;
    }
    case 6:
    case 7: {
        if (arg >= NUM_ANCHORS || anchors[arg] == 0)
            return 0;
        intptr_t diff = (intptr_t)anchors[arg] - (intptr_t)target;
        int32_t delta = (int32_t)(diff / 4);
        uint32_t base_op = (p->kind == 7u) ? 0x94000000u : 0x14000000u;
        *out_word = base_op | ((uint32_t)delta & 0x03ffffffu);
        return 1;
    }
    default:
        return 0;
    }
}

static int flag_enabled(uint32_t flag_bit, int32_t flags, int32_t city_limit) {
    if (flag_bit == 0u)
        return (flags & FLAG_HYPER) != 0;
    if (flag_bit == 1u)
        return (flags & FLAG_CITY) != 0 && city_limit > 0;
    if (flag_bit == 2u)
        return (flags & FLAG_APP) != 0;
    return 0;
}

static int32_t patch_hyper(const elf_info_t *ei, int32_t flags, uintptr_t page_size) {
    if ((flags & FLAG_HYPER) == 0)
        return 0;

    int32_t patched = 0;
    for (int i = 0; i < 6; i++) {
        uintptr_t addr = lookup_dynsym(ei, DEVICE_SYMS[i].name);
        if (addr && addr_in_exec(ei, addr)) {
            uint32_t *fn = (uint32_t *)addr;
            if (write_insn(&fn[0], DEVICE_SYMS[i].ins0, page_size))
                patched++;
            if (write_insn(&fn[1], DEVICE_SYMS[i].ins1, page_size))
                patched++;
        }
    }

    uintptr_t zero_anchors[NUM_ANCHORS] = { 0, 0, 0, 0 };
    for (unsigned r_idx = 0; r_idx < sizeof(RULES) / sizeof(RULES[0]); r_idx++) {
        const struct rule_def *r = &RULES[r_idx];
        if (r->target != TARGET_HYPER)
            continue;
        uint32_t *hits[MAX_HITS];
        int nhits = match_rule(ei, r, zero_anchors, hits);
        for (int h = 0; h < nhits; h++) {
            for (uint32_t k = 0; k < r->npatch && k < MAX_PATCHES; k++) {
                uint32_t *target = hits[h] + r->patches[k].offset;
                uint32_t word = 0;
                if (compute_patch_word(&r->patches[k], target, 0, zero_anchors, &word)) {
                    if (write_insn(target, word, page_size))
                        patched++;
                }
            }
        }
    }
    return patched;
}

static int32_t patch_app(const elf_info_t *ei, int32_t flags, int32_t city_limit, uintptr_t page_size) {
    uintptr_t anchors[NUM_ANCHORS];
    if (flags & FLAG_APP)
        resolve_anchors(ei, anchors);
    else {
        for (int i = 0; i < NUM_ANCHORS; i++)
            anchors[i] = 0;
    }

    int32_t patched = 0;
    int32_t chosen_variant = 0;

    if (flags & FLAG_APP) {
        int v1 = 0, v2 = 0;
        for (unsigned r_idx = 0; r_idx < sizeof(RULES) / sizeof(RULES[0]); r_idx++) {
            const struct rule_def *r = &RULES[r_idx];
            if (r->target != TARGET_APP || r->variant == 0)
                continue;
            uint32_t *hits[MAX_HITS];
            if (match_rule(ei, r, anchors, hits) > 0) {
                if (r->variant == 1) v1++;
                else if (r->variant == 2) v2++;
            }
        }
        if (v1 > 0 || v2 > 0)
            chosen_variant = (v1 >= v2) ? 1 : 2;
    }

    for (unsigned r_idx = 0; r_idx < sizeof(RULES) / sizeof(RULES[0]); r_idx++) {
        const struct rule_def *r = &RULES[r_idx];
        if (r->target != TARGET_APP)
            continue;
        if (r->variant == 0) {
            if ((flags & FLAG_CITY) == 0 || city_limit <= 0)
                continue;
        } else {
            if ((flags & FLAG_APP) == 0 || r->variant != chosen_variant)
                continue;
        }

        uint32_t *hits[MAX_HITS];
        int nhits = match_rule(ei, r, anchors, hits);
        for (int h = 0; h < nhits; h++) {
            for (uint32_t k = 0; k < r->npatch && k < MAX_PATCHES; k++) {
                if (!flag_enabled(r->patches[k].flag_bit, flags, city_limit))
                    continue;
                uint32_t *target = hits[h] + r->patches[k].offset;
                uint32_t word = 0;
                if (compute_patch_word(&r->patches[k], target, city_limit, anchors, &word)) {
                    if (write_insn(target, word, page_size))
                        patched++;
                }
            }
        }
    }
    return patched;
}

__attribute__((visibility("default")))
int32_t Java_com_gauguin_advanced_GauguinNative_nativePatchWeather(
    void *env, void *cls, int64_t elf_base, int32_t target,
    int32_t flags, int32_t city_limit, int32_t page_size) {
    (void)env;
    (void)cls;
    if (flags == 0 || elf_base == 0)
        return 0;

    uintptr_t psize = (uint32_t)page_size;
    if (psize < 4096u || (psize & (psize - 1u)) != 0u)
        psize = 4096u;

    elf_info_t ei;
    if (!parse_elf((uintptr_t)elf_base, psize, &ei))
        return -1;

    if (target == TARGET_HYPER)
        return patch_hyper(&ei, flags, psize);
    if (target == TARGET_APP)
        return patch_app(&ei, flags, city_limit, psize);
    return 0;
}

typedef void *(*loader_dlopen_fn)(const char *filename, int flags, const void *caller_addr);
typedef void *(*loader_android_dlopen_ext_fn)(const char *filename, int flags, const void *extinfo, const void *caller_addr);
typedef int (*sysprop_get_fn)(const char *name, char *value);
typedef int (*android_log_print_fn)(int prio, const char *tag, const char *fmt, ...);

static loader_dlopen_fn orig_loader_dlopen;
static loader_android_dlopen_ext_fn orig_loader_android_dlopen_ext;
static sysprop_get_fn s_sysprop_get;
static android_log_print_fn s_log_print;

static int s_weather_pid;
static int s_non_weather_pid;
static int s_patched_hyper_pid;
static int s_patched_app_pid;

static int parse_hex_u64(const char *s, int len, uintptr_t *out) {
    if (len <= 0)
        return 0;
    uintptr_t v = 0;
    for (int i = 0; i < len; i++) {
        char c = s[i];
        uintptr_t d;
        if (c >= '0' && c <= '9') d = (uintptr_t)(c - '0');
        else if (c >= 'a' && c <= 'f') d = (uintptr_t)(c - 'a' + 10);
        else if (c >= 'A' && c <= 'F') d = (uintptr_t)(c - 'A' + 10);
        else return 0;
        v = (v << 4) | d;
    }
    *out = v;
    return 1;
}

static int str_ends_with(const char *s, int slen, const char *suf, int suflen) {
    if (slen < suflen)
        return 0;
    for (int i = 0; i < suflen; i++) {
        if (s[slen - suflen + i] != suf[i])
            return 0;
    }
    return 1;
}

static int match_lib_arg(const char *filename, const char *libname) {
    if (!filename)
        return 0;
    unsigned long flen = c_strlen(filename);
    unsigned long llen = c_strlen(libname);
    if (flen < llen)
        return 0;
    if (!str_ends_with(filename, (int)flen, libname, (int)llen))
        return 0;
    return (flen == llen || filename[flen - llen - 1] == '/');
}

static uintptr_t match_maps_line(const char *line, int len, const char *suffix, int suflen) {
    while (len > 0 && (line[len - 1] == '\n' || line[len - 1] == '\r'))
        len--;
    if (!str_ends_with(line, len, suffix, suflen))
        return 0;

    int i = 0;
    while (i < len && line[i] != '-')
        i++;
    if (i == 0 || i >= len)
        return 0;
    uintptr_t start = 0;
    if (!parse_hex_u64(line, i, &start))
        return 0;

    /* Skip end address -> perms */
    while (i < len && line[i] != ' ')
        i++;
    while (i < len && line[i] == ' ')
        i++;
    if (i >= len || line[i] != 'r')
        return 0;

    /* Skip perms -> offset */
    while (i < len && line[i] != ' ')
        i++;
    while (i < len && line[i] == ' ')
        i++;
    int off_s = i;
    while (i < len && line[i] != ' ')
        i++;
    uintptr_t offset = 1;
    if (!parse_hex_u64(line + off_s, i - off_s, &offset) || offset != 0)
        return 0;

    return start;
}

static uintptr_t find_elf_base_by_suffix(const char *suffix) {
    int fd = (int)sys_openat(AT_FDCWD, "/proc/self/maps", O_RDONLY | O_CLOEXEC);
    if (fd < 0)
        return 0;

    int suflen = (int)c_strlen(suffix);
    char buf[4096];
    int carry = 0;
    uintptr_t found = 0;

    for (;;) {
        long n = sys_read(fd, buf + carry, (unsigned long)(sizeof(buf) - 1u - (unsigned)carry));
        if (n <= 0)
            break;
        int total = carry + (int)n;
        int line_start = 0;
        for (int i = 0; i < total; i++) {
            if (buf[i] == '\n') {
                found = match_maps_line(buf + line_start, i - line_start, suffix, suflen);
                if (found)
                    goto out;
                line_start = i + 1;
            }
        }
        carry = total - line_start;
        if (carry >= (int)sizeof(buf) - 1)
            carry = 0;
        else if (carry > 0 && line_start > 0) {
            for (int k = 0; k < carry; k++)
                buf[k] = buf[line_start + k];
        }
    }
    if (carry > 0)
        found = match_maps_line(buf, carry, suffix, suflen);

out:
    sys_close(fd);
    return found;
}

static int is_weather_process(int pid) {
    if (__atomic_load_n(&s_weather_pid, __ATOMIC_ACQUIRE) == pid)
        return 1;
    if (__atomic_load_n(&s_non_weather_pid, __ATOMIC_ACQUIRE) == pid)
        return 0;

    int fd = (int)sys_openat(AT_FDCWD, "/proc/self/cmdline", O_RDONLY | O_CLOEXEC);
    if (fd < 0)
        return 0;
    char cmd[64];
    long n = sys_read(fd, cmd, sizeof(cmd) - 1);
    sys_close(fd);
    if (n <= 0)
        return 0;
    cmd[n] = '\0';

    if (c_strcmp(cmd, "com.miui.weather2") == 0) {
        __atomic_store_n(&s_weather_pid, pid, __ATOMIC_RELEASE);
        return 1;
    }
    if (c_strcmp(cmd, "usap64") != 0 && cmd[0] != '\0')
        __atomic_store_n(&s_non_weather_pid, pid, __ATOMIC_RELEASE);
    return 0;
}

static uintptr_t lookup_elf_sym_by_suffix(const char *suffix, const char *sym_name) {
    uintptr_t base = find_elf_base_by_suffix(suffix);
    if (!base)
        return 0;
    elf_info_t ei;
    if (!parse_elf(base, 4096u, &ei))
        return 0;
    return lookup_dynsym(&ei, sym_name);
}

static int32_t read_weather_flags(void) {
    sysprop_get_fn fn = __atomic_load_n(&s_sysprop_get, __ATOMIC_ACQUIRE);
    if (!fn) {
        fn = (sysprop_get_fn)lookup_elf_sym_by_suffix("/libc.so", "__system_property_get");
        if (fn)
            __atomic_store_n(&s_sysprop_get, fn, __ATOMIC_RELEASE);
    }
    if (!fn)
        return FLAG_HYPER | FLAG_APP | FLAG_CITY;

    char val[92];
    val[0] = '\0';
    int len = fn("persist.sys.gauguin_weather", val);
    if (len == 1 && val[0] >= '0' && val[0] <= '7')
        return (int32_t)(val[0] - '0');
    return FLAG_HYPER | FLAG_APP | FLAG_CITY;
}

static void log_weather_patch(const char *lib, int32_t count, int32_t flags) {
    android_log_print_fn lfn = __atomic_load_n(&s_log_print, __ATOMIC_ACQUIRE);
    if (!lfn) {
        lfn = (android_log_print_fn)lookup_elf_sym_by_suffix("/liblog.so", "__android_log_print");
        if (lfn)
            __atomic_store_n(&s_log_print, lfn, __ATOMIC_RELEASE);
    }
    if (lfn)
        lfn(4 /* ANDROID_LOG_INFO */, "GauguinWeather", "patched %s: %d (flags=%d)", lib, count, flags);
}

static void maybe_patch_weather(const char *filename) {
    int is_hyper = match_lib_arg(filename, "libhyper_opengl.so");
    int is_app = !is_hyper && match_lib_arg(filename, "libapp.so");
    if (!is_hyper && !is_app)
        return;

    int pid = (int)sys_getpid();
    if (!is_weather_process(pid))
        return;

    if (is_hyper) {
        if (__atomic_exchange_n(&s_patched_hyper_pid, pid, __ATOMIC_ACQ_REL) == pid)
            return;
        int32_t flags = read_weather_flags();
        if ((flags & FLAG_HYPER) == 0) {
            log_weather_patch("libhyper_opengl.so", 0, flags);
            return;
        }
        uintptr_t base = find_elf_base_by_suffix("/libhyper_opengl.so");
        elf_info_t ei;
        int32_t rc = (base && parse_elf(base, 4096u, &ei)) ? patch_hyper(&ei, flags, 4096u) : -1;
        log_weather_patch("libhyper_opengl.so", rc, flags);
        return;
    }

    if (__atomic_exchange_n(&s_patched_app_pid, pid, __ATOMIC_ACQ_REL) == pid)
        return;
    int32_t flags = read_weather_flags();
    if ((flags & (FLAG_APP | FLAG_CITY)) == 0) {
        log_weather_patch("libapp.so", 0, flags);
        return;
    }
    uintptr_t base = find_elf_base_by_suffix("/libapp.so");
    elf_info_t ei;
    int32_t rc = (base && parse_elf(base, 4096u, &ei)) ? patch_app(&ei, flags, 1023, 4096u) : -1;
    log_weather_patch("libapp.so", rc, flags);
}

static void *hook_loader_dlopen(const char *filename, int flags, const void *caller_addr) {
    loader_dlopen_fn orig = __atomic_load_n(&orig_loader_dlopen, __ATOMIC_ACQUIRE);
    void *ret = orig ? orig(filename, flags, caller_addr) : 0;
    if (ret && filename)
        maybe_patch_weather(filename);
    return ret;
}

static void *hook_loader_android_dlopen_ext(const char *filename, int flags,
                                            const void *extinfo, const void *caller_addr) {
    loader_android_dlopen_ext_fn orig = __atomic_load_n(&orig_loader_android_dlopen_ext, __ATOMIC_ACQUIRE);
    void *ret = orig ? orig(filename, flags, extinfo, caller_addr) : 0;
    if (ret && filename)
        maybe_patch_weather(filename);
    return ret;
}

static void patch_reloc_table(const elf_info_t *ei, const Elf64_Rela_t *relas, uint64_t bytes) {
    if (!relas || bytes < sizeof(Elf64_Rela_t) || !ei->symtab || !ei->strtab)
        return;
    uint64_t count = bytes / sizeof(Elf64_Rela_t);
    for (uint64_t i = 0; i < count; i++) {
        uint32_t rtype = (uint32_t)(relas[i].r_info & 0xffffffffu);
        if (rtype != R_AARCH64_JUMP_SLOT && rtype != R_AARCH64_GLOB_DAT)
            continue;
        uint32_t symidx = (uint32_t)(relas[i].r_info >> 32);
        const Elf64_Sym_t *sym = (const Elf64_Sym_t *)(ei->symtab + (uintptr_t)symidx * ei->syment);
        const char *name = ei->strtab + sym->st_name;

        uintptr_t hook_addr = 0;
        uintptr_t *slot = (uintptr_t *)(ei->load_bias + (uintptr_t)relas[i].r_offset);
        uintptr_t cur = *slot;
        if (cur == 0)
            continue;

        if (c_strcmp(name, "__loader_dlopen") == 0) {
            hook_addr = (uintptr_t)hook_loader_dlopen;
            if (cur != hook_addr)
                __atomic_store_n(&orig_loader_dlopen, (loader_dlopen_fn)cur, __ATOMIC_RELEASE);
        } else if (c_strcmp(name, "__loader_android_dlopen_ext") == 0) {
            hook_addr = (uintptr_t)hook_loader_android_dlopen_ext;
            if (cur != hook_addr)
                __atomic_store_n(&orig_loader_android_dlopen_ext, (loader_android_dlopen_ext_fn)cur, __ATOMIC_RELEASE);
        }

        if (hook_addr && cur != hook_addr) {
            uintptr_t page = (uintptr_t)slot & ~(uintptr_t)4095u;
            if (sys_mprotect((void *)page, 4096u, PROT_READ | PROT_WRITE) >= 0) {
                *slot = hook_addr;
                sys_mprotect((void *)page, 4096u, PROT_READ);
            }
        }
    }
}

__attribute__((constructor))
static void gauguin_weather_init(void) {
    uintptr_t libdl_base = find_elf_base_by_suffix("/libdl.so");
    if (!libdl_base)
        return;
    elf_info_t ei;
    if (!parse_elf(libdl_base, 4096u, &ei))
        return;
    patch_reloc_table(&ei, ei.jmprel, ei.pltrelsz);
    patch_reloc_table(&ei, ei.rela, ei.relasz);
}
