const multer = require('multer');

const IMAGE = /^image\/(jpeg|jpg|png|gif|webp|svg\+xml)$/;
const VIDEO = /^video\/(mp4|webm)$/;
const IMAGE_EXT = /^(jpe?g|png|gif|webp|svg)$/;
const VIDEO_EXT = /^(mp4|webm)$/;

const ext = (file) => (file.originalname || '').split('.').pop().toLowerCase();

const make = (maxBytes, mimeOk, extOk) => multer({
    storage: multer.memoryStorage(),
    limits: { fileSize: maxBytes, files: 1 },
    fileFilter: (_req, file, cb) => {
        if (mimeOk.test(file.mimetype) || extOk.test(ext(file))) return cb(null, true);
        const err = new Error('Tipo de arquivo não permitido');
        err.status = 415;
        cb(err);
    },
});

const imageUpload = make(10 * 1024 * 1024, IMAGE, IMAGE_EXT);   // fotos: até 10 MB
const videoUpload = make(60 * 1024 * 1024, VIDEO, VIDEO_EXT);   // vídeos: até 60 MB
// Admin (GIFs/vídeos de exercício, patrocinadores): imagem ou vídeo
const mediaUpload = make(60 * 1024 * 1024, new RegExp(`${IMAGE.source}|${VIDEO.source}`), new RegExp(`${IMAGE_EXT.source}|${VIDEO_EXT.source}`));

/** Envolve um multer.single('file') e traduz erros do multer em 413/400. */
const single = (uploader) => (req, res, next) => uploader.single('file')(req, res, (err) => {
    if (!err) return next();
    if (err instanceof multer.MulterError) {
        err.status = err.code === 'LIMIT_FILE_SIZE' ? 413 : 400;
        err.message = err.code === 'LIMIT_FILE_SIZE' ? 'Arquivo grande demais' : 'Envio inválido';
    }
    next(err);
});

// Compatibilidade com o nome antigo
const upload = mediaUpload;

module.exports = { upload, imageUpload, videoUpload, mediaUpload, single };
